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
import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.thymeleaf.dialect.IDialect;
import org.thymeleaf.spring5.expression.IThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContextWrapper;
import org.thymeleaf.spring5.util.SpringStandardExpressionUtils;
import org.thymeleaf.standard.util.StandardExpressionUtils;
import org.thymeleaf.testing.templateengine.context.web.SpringWebProcessingContextBuilder;
import org.thymeleaf.testing.templateengine.engine.TestExecutor;
import org.thymeleaf.tests.util.SpringSpecificVersionUtils;
import org.thymeleaf.tests.util.TestExecutorFactory;
import org.thymeleaf.util.ExpressionUtils;


public class Cve202641901Test {


    // Upstream's StandardExpressionUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testOgnlScannerIgnoresCase() {
        Assert.assertTrue(StandardExpressionUtils.containsOGNLInstantiationOrStaticOrParam("NEW "));
        Assert.assertTrue(StandardExpressionUtils.containsOGNLInstantiationOrStaticOrParam("nEw "));
        Assert.assertTrue(StandardExpressionUtils.containsOGNLInstantiationOrStaticOrParam("NeW "));
        Assert.assertTrue(StandardExpressionUtils.containsOGNLInstantiationOrStaticOrParam("PARAM.a"));
        Assert.assertTrue(StandardExpressionUtils.containsOGNLInstantiationOrStaticOrParam("pArAm.a"));
    }


    // Upstream's SpringStandardExpressionUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testSpelScannerIgnoresCase() {
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("NEW "));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("nEw "));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("NeW "));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("NEW\nT(a.b.Some newClass)new"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("NEW\tT(a.b.Some newClass)new"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("PARAM.a"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("pArAm.a"));
    }


    // Upstream's SpringStandardExpressionUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd). These hold at baseline
    // too: 3.0.15 scans the raw text, so the stripped whitespace 3.1 repaired never reached it. Kept as a guard.
    @Test
    public void testSpelScannerKeepsWhitespaceBoundaries() {
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("new\newnew"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("new\tewnew"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("new\nT(a.b.Some newClass)new"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("new\tT(a.b.Some newClass)new"));
    }


    // Upstream's instancestaticrestrictions44-51 and 60 (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testTemplatesSpel() throws Exception {
        final SpringWebProcessingContextBuilder contextBuilder = new SpringWebProcessingContextBuilder();
        contextBuilder.setApplicationContextConfigLocation(null);
        final TestExecutor executor = TestExecutorFactory.createTestExecutor();
        executor.setProcessingContextBuilder(contextBuilder);
        executor.setDialects(Arrays.asList(new IDialect[] { SpringSpecificVersionUtils.createSpringStandardDialectInstance()}));
        executor.execute("classpath:templateengine/backpatch/cve202641901");
        Assert.assertTrue(executor.isAllOK());
    }


    // Upstream's testNormalizeExpression (thymeleaf/thymeleaf@fc17ebbcd). Reflection only so that it fails
    // instead of breaking compilation when the fix is reverted.
    @Test
    public void testNormalizeExpression() throws Exception {
        Assert.assertNull(normalize(null, false));
        Assert.assertEquals("", normalize("", false));
        final String exp00 = "${something}";
        Assert.assertSame(exp00, normalize(exp00, false));
        Assert.assertEquals("${some thing}", normalize("${some thing}", false));
        Assert.assertEquals("${some thing}", normalize("${some \0thing}", false));
        Assert.assertEquals("${some \nthing}", normalize("${some \nthing}", false));
        Assert.assertEquals("${some  thing}", normalize("${some \tthing}", false));
        Assert.assertEquals("${some t  hing}", normalize("${some t\t\thing}", false));
        Assert.assertEquals(" ${some t  hing}", normalize("\t${some t\t\thing}", false));
        Assert.assertEquals(" ${some thing}", normalize("\t${some thing}", false));
        Assert.assertEquals(" ${some t  hing} ", normalize("\t${some t\t\thing}\t", false));
        Assert.assertEquals(" ${some thing} ", normalize("\t${some thing}\t", false));
        Assert.assertEquals("${some t  hing} ", normalize("${some t\t\thing}\t", false));
        Assert.assertEquals("${some thing}", normalize("\0${some t\0\0hing}", false));
        Assert.assertEquals("${some thing}", normalize("\0${some thing}", false));
        Assert.assertEquals("${some thing}", normalize("\0${some t\0\0hing}\0", false));
        Assert.assertEquals("${some thing}", normalize("\0${some thing}\0", false));
        Assert.assertEquals("${some thing}", normalize("${some t\0\0hing}\0", false));
        Assert.assertEquals("${some thing}", normalize("${Some T\0\0hing}\0", true));
        Assert.assertEquals("${Some Thing}", normalize("${Some T\0\0hing}\0", false));
    }


    // Upstream's ExpressionUtilsTest additions for the prefixes this fix adds (thymeleaf/thymeleaf@8af2373885),
    // through the public type locator. Assertions on 3.1-only lists and methods are not ported.
    @Test
    public void testTypeReferencesRefusedSpel() {
        final ThymeleafEvaluationContext context = new ThymeleafEvaluationContext(new StaticApplicationContext(), null);
        final String[] blocked = new String[] {
                "groovy.X", "io.netty.X", "kotlin.X", "org.apache.logging.X", "org.codehaus.groovy.X",
                "org.eclipse.jetty.X", "org.glassfish.X", "org.jboss.X", "org.jetbrains.kotlin.X", "org.jruby.X",
                "org.junit.X", "org.mortbay.jetty.X", "org.python.X", "org.springframework.X", "scala.X" };
        for (final String type : blocked) {
            Assert.assertTrue(type, isRefused(context, type));
        }
        Assert.assertFalse(isRefused(context, "com.whatever.X"));
        Assert.assertFalse(isRefused(context, "org.thymeleaf.X"));
    }


    // Test written by us: upstream has no direct test of the SimpleEvaluationContext switch
    @Test
    public void testRestrictedModeHasNoConstructorsTypesOrBeans() {
        assertRestrictedMode(new ThymeleafEvaluationContext(new StaticApplicationContext(), null));
        assertRestrictedMode(new ThymeleafEvaluationContextWrapper(new StandardEvaluationContext()));
    }


    private static void assertRestrictedMode(final IThymeleafEvaluationContext thymeleafContext) {
        final EvaluationContext context = (EvaluationContext) thymeleafContext;
        final int methodResolvers = context.getMethodResolvers().size();
        final int propertyAccessors = context.getPropertyAccessors().size();
        thymeleafContext.setVariableAccessRestricted(true);
        Assert.assertTrue(context.getConstructorResolvers().isEmpty());
        Assert.assertNull(context.getBeanResolver());
        try {
            context.getTypeLocator().findType("java.lang.String");
            Assert.fail("Expected no type to resolve in restricted mode");
        } catch (final EvaluationException e) {
            Assert.assertNotNull(e.getMessage());
        }
        Assert.assertEquals(methodResolvers, context.getMethodResolvers().size());
        Assert.assertEquals(propertyAccessors, context.getPropertyAccessors().size());
        thymeleafContext.setVariableAccessRestricted(false);
        Assert.assertFalse(context.getConstructorResolvers().isEmpty());
    }


    private static boolean isRefused(final ThymeleafEvaluationContext context, final String type) {
        try {
            context.getTypeLocator().findType(type);
            return false;
        } catch (final EvaluationException e) {
            return e.getMessage().contains("forbidden");
        }
    }


    private static String normalize(final String expression, final boolean normalizeCase) throws Exception {
        final Method method = ExpressionUtils.class.getMethod("normalize", String.class, boolean.class);
        return (String) method.invoke(null, expression, Boolean.valueOf(normalizeCase));
    }


}
