/*
 * =============================================================================
 * 
 *   Copyright (c) 2011-2016, The THYMELEAF team (http://www.thymeleaf.org)
 * 
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 * 
 *       http://www.apache.org/licenses/LICENSE-2.0
 * 
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 * 
 * =============================================================================
 */
package org.thymeleaf.backpatch;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.context.ApplicationContext;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.MethodResolver;
import org.springframework.expression.PropertyAccessor;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.springframework.http.HttpMethod;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring5.SpringTemplateEngine;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContextWrapper;
import org.thymeleaf.templateresolver.StringTemplateResolver;


/*
 * Written for this port: upstream has no test of this rule.
 */
public class Cve202640477ClassMethodsTest {

    // Upstream's list (thymeleaf/thymeleaf@2f1298367, @820f20bc9), and Object's own two
    private static final Set<String> ALLOWED =
            new HashSet<String>(Arrays.asList(
                    "getName", "getSimpleName", "isAssignableFrom", "isInstance", "isInterface", "isPrimitive",
                    "isRecord", "isAnnotation", "isArray", "isEnum", "getClass", "toString"));


    public static class ApplicationBean {
        private int count = 0;
        public void setCount(final int count) {
            this.count = count;
        }
        public String getTitle() {
            return "a title";
        }
        public void setTitle(final String title) {
            // Nothing to keep
        }
        public static String describe() {
            return "described";
        }
    }


    // With a view there is a ThymeleafEvaluationContext, without one (as in e-mail templates) Spring's own context, wrapped
    private static List<EvaluationContext> contexts() {
        return Arrays.asList(
                new ThymeleafEvaluationContext(new StaticApplicationContext(), null),
                new ThymeleafEvaluationContextWrapper(new StandardEvaluationContext()));
    }


    @Test
    public void methodsOfClassAreRefusedOnTheClassOfAnApplicationObject() throws Exception {
        for (final EvaluationContext context : contexts()) {
            final Set<String> reachable = new TreeSet<String>();
            for (final Method method : Class.class.getDeclaredMethods()) {
                if (Modifier.isPublic(method.getModifiers()) && !ALLOWED.contains(method.getName())
                        && resolves(context, ApplicationBean.class, method)) {
                    reachable.add(method.getName());
                }
            }
            Assert.assertEquals("methods of java.lang.Class that an expression can call", new TreeSet<String>(), reachable);
        }
    }


    // Since Spring 5.3 a method can also be named in full as a property
    @Test
    public void propertiesOfClassAreRefusedOnTheClassOfAnApplicationObject() throws Exception {
        for (final EvaluationContext context : contexts()) {
            final Set<String> readable = new TreeSet<String>();
            for (final String property : new String[] {
                    "classLoader", "protectionDomain", "methods", "constructors", "declaredFields",
                    "getClassLoader", "getProtectionDomain", "getMethods", "getConstructors", "getDeclaredFields" }) {
                if (canRead(context, ApplicationBean.class, property)) {
                    readable.add(property);
                }
            }
            Assert.assertEquals("properties of java.lang.Class that an expression can read", new TreeSet<String>(), readable);
        }
    }


    @Test
    public void containerObjectsAreRefused() throws Exception {
        for (final EvaluationContext context : contexts()) {
            final StaticApplicationContext container = new StaticApplicationContext();
            Assert.assertFalse(resolves(context, container, ApplicationContext.class.getMethod("getId")));
            Assert.assertFalse(canRead(context, container, "id"));
            Assert.assertFalse(canWrite(context, container, "id"));
            Assert.assertFalse(resolves(context, new URLClassLoader(new URL[0]), URLClassLoader.class.getMethod("getURLs")));
        }
    }


    @Test
    public void containerObjectsAndClassesAreRefusedInOgnl() {
        final Context context = new Context();
        context.setVariable("container", new StaticApplicationContext());
        context.setVariable("bean", new ApplicationBean());
        for (final String expression : new String[] {
                "container.getId()", "container.id", "bean.getClass().getClassLoader()", "bean.class.classLoader" }) {
            try {
                process(expression, context);
            } catch (final TemplateProcessingException e) {
                Throwable cause = e;
                while (cause.getCause() != null) {
                    cause = cause.getCause();
                }
                Assert.assertTrue(expression + ": " + cause.getMessage(), cause.getMessage().contains("is forbidden for type"));
                continue;
            }
            Assert.fail(expression + " was evaluated");
        }
    }


    @Test
    public void ordinaryUseStaysAllowedInOgnl() {
        final Context context = new Context();
        context.setVariable("bean", new ApplicationBean());
        context.setVariable("error", new RuntimeException("a message"));
        Assert.assertEquals("<p>a title</p>", process("bean.title", context));
        Assert.assertEquals("<p>a message</p>", process("error.message", context));
        Assert.assertEquals("<p>a message</p>", process("error.getMessage()", context));
        Assert.assertEquals("<p>ApplicationBean</p>", process("bean.class.simpleName", context));
        Assert.assertEquals("<p>ApplicationBean</p>", process("bean.getClass().getSimpleName()", context));
    }


    // The code generation packages of upstream's 3.1.4.RELEASE that 3.0.15 did not list
    @Test
    public void typeReferencesToCodeGenerationLibrariesAreRefused() {
        for (final EvaluationContext context : contexts()) {
            for (final String type : new String[] {
                    "com.squareup.javapoet.X", "net.bytebuddy.X", "net.sf.cglib.X", "javassist.X", "javax0.geci.X",
                    "org.apache.bcel.X", "org.aspectj.X", "org.javassist.X", "org.mockito.X", "org.objectweb.asm.X",
                    "org.objenesis.X" }) {
                try {
                    context.getTypeLocator().findType(type);
                    Assert.fail(type);
                } catch (final EvaluationException e) {
                    Assert.assertTrue(e.getMessage(), e.getMessage().startsWith("Access is forbidden for type"));
                }
            }
        }
    }


    @Test
    public void ordinaryUseStaysAllowed() throws Exception {
        for (final EvaluationContext context : contexts()) {
            final ApplicationBean bean = new ApplicationBean();
            Assert.assertEquals("a title", evaluate(context, bean, "title"));
            Assert.assertEquals("a title", evaluate(context, bean, "getTitle()"));
            Assert.assertEquals("described", evaluate(context, bean, "getClass().describe()"));
            Assert.assertEquals("ApplicationBean", evaluate(context, bean, "getClass().getSimpleName()"));
            Assert.assertEquals(ApplicationBean.class.getName(), evaluate(context, bean, "class.name"));
            Assert.assertTrue(canWrite(context, bean, "title"));
            for (final Exception exception : new Exception[] {
                    new IllegalStateException("a message"), new RuntimeException("a message"), new ClassCastException("a message") }) {
                Assert.assertEquals("a message", evaluate(context, exception, "message"));
                Assert.assertEquals("a message", evaluate(context, exception, "getMessage()"));
            }
            Assert.assertEquals("/path", evaluate(context, new URL("http://example.com/path"), "getPath()"));
        }
    }


    // Templates rendered without a view, as for e-mails
    @Test
    public void variablesAndMapKeysComeBeforePropertiesOfTheirContainer() {
        final SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(new StringTemplateResolver());
        final Map<String, Object> map = new HashMap<String, Object>();
        final Context context = new Context();
        context.setVariable("map", map);
        for (final String name : new String[] { "empty", "size", "values", "class" }) {
            map.put(name, "a value");
            if (!"class".equals(name)) {
                context.setVariable(name, "a value");
                Assert.assertEquals("<p>a value</p>", engine.process("<p th:text=\"${" + name + "}\">...</p>", context));
            }
            Assert.assertEquals("<p>a value</p>", engine.process("<p th:text=\"${map." + name + "}\">...</p>", context));
        }
    }


    @Test
    public void assignmentsStillConvertTheirValue() {
        for (final EvaluationContext context : contexts()) {
            final ApplicationBean bean = new ApplicationBean();
            new SpelExpressionParser().parseExpression("count").setValue(context, bean, "3");
            Assert.assertEquals(3, bean.count);
        }
    }


    @Test
    public void enumsOfRefusedPackagesStillShowTheNameOfTheirClass() {
        for (final EvaluationContext context : contexts()) {
            Assert.assertEquals(HttpMethod.class.getName(), evaluate(context, HttpMethod.GET, "class.name"));
        }
    }


    private static String process(final String expression, final Context context) {
        return new TemplateEngine().process("<p th:text=\"${" + expression + "}\">...</p>", context);
    }


    private static Object evaluate(final EvaluationContext context, final Object root, final String expression) {
        return new SpelExpressionParser().parseExpression(expression).getValue(context, root);
    }


    private static boolean resolves(final EvaluationContext context, final Object target, final Method method) throws Exception {
        final List<TypeDescriptor> argumentTypes = new ArrayList<TypeDescriptor>();
        for (final Class<?> parameterType : method.getParameterTypes()) {
            argumentTypes.add(TypeDescriptor.valueOf(parameterType));
        }
        try {
            for (final MethodResolver resolver : context.getMethodResolvers()) {
                if (resolver.resolve(context, target, method.getName(), argumentTypes) != null) {
                    return true;
                }
            }
            return false;
        } catch (final EvaluationException e) {
            return false;
        }
    }


    private static boolean canRead(final EvaluationContext context, final Object target, final String name) throws Exception {
        try {
            for (final PropertyAccessor accessor : context.getPropertyAccessors()) {
                if (accessor.getSpecificTargetClasses() == null && accessor.canRead(context, target, name)) {
                    return true;
                }
            }
            return false;
        } catch (final EvaluationException e) {
            return false;
        }
    }


    private static boolean canWrite(final EvaluationContext context, final Object target, final String name) throws Exception {
        try {
            for (final PropertyAccessor accessor : context.getPropertyAccessors()) {
                if (accessor.getSpecificTargetClasses() == null && accessor.canWrite(context, target, name)) {
                    return true;
                }
            }
            return false;
        } catch (final EvaluationException e) {
            return false;
        }
    }

}
