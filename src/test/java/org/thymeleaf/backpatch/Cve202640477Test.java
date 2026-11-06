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

import java.util.Arrays;

import org.junit.Assert;
import org.junit.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.spel.support.StandardEvaluationContext;
import org.thymeleaf.dialect.IDialect;
import org.thymeleaf.spring5.expression.IThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContext;
import org.thymeleaf.spring5.expression.ThymeleafEvaluationContextWrapper;
import org.thymeleaf.testing.templateengine.context.web.SpringWebProcessingContextBuilder;
import org.thymeleaf.testing.templateengine.engine.TestExecutor;
import org.thymeleaf.tests.util.SpringSpecificVersionUtils;
import org.thymeleaf.tests.util.TestExecutorFactory;


public class Cve202640477Test {


    // Upstream's accessrestrictions30-34 (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testRestrictedExpressionObjectsOgnl() throws Exception {
        final TestExecutor executor = TestExecutorFactory.createTestExecutor();
        executor.execute("classpath:templateengine/backpatch/cve202640477/common");
        Assert.assertTrue(executor.isAllOK());
    }


    // Upstream's accessrestrictions30-34 and instancestaticrestrictions52 (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testRestrictedExpressionObjectsSpel() throws Exception {
        final SpringWebProcessingContextBuilder contextBuilder = new SpringWebProcessingContextBuilder();
        contextBuilder.setApplicationContextConfigLocation(null);
        final TestExecutor executor = TestExecutorFactory.createTestExecutor();
        executor.setProcessingContextBuilder(contextBuilder);
        executor.setDialects(Arrays.asList(new IDialect[] { SpringSpecificVersionUtils.createSpringStandardDialectInstance()}));
        executor.execute("classpath:templateengine/backpatch/cve202640477");
        Assert.assertTrue(executor.isAllOK());
    }


    // Test written by us: upstream asserts this through ExpressionUtils internals 3.0.15 does not have
    @Test
    public void testTypeReferencesRefusedSpel() {
        final ThymeleafEvaluationContext context = new ThymeleafEvaluationContext(new StaticApplicationContext(), null);
        final String[] blocked = new String[] {
                "com.zaxxer.hikari.X", "com.fasterxml.jackson.X", "tools.jackson.X",
                "org.apache.tomcat.jdbc.X", "org.apache.commons.dbcp2.X",
                "org.apache.commons.lang.reflect.X", "org.apache.commons.lang3.reflect.X",
                "org.springframework.core.X" };
        for (final String type : blocked) {
            Assert.assertTrue(type, isRefused(context, type));
        }
        Assert.assertFalse(isRefused(context, "com.whatever.X"));
        Assert.assertFalse(isRefused(context, "org.thymeleaf.X"));
    }


    // Test written by us
    @Test
    public void testRestrictedLookupInEvaluationContexts() {
        assertRestrictedLookup(new ThymeleafEvaluationContext(new StaticApplicationContext(), null));
        assertRestrictedLookup(new ThymeleafEvaluationContextWrapper(new StandardEvaluationContext()));
    }


    private static void assertRestrictedLookup(final IThymeleafEvaluationContext context) {
        for (final String name : new String[] { "ctx", "vars", "root", "this", "execInfo" }) {
            context.setVariableAccessRestricted(false);
            context.lookupVariable(name);
            context.setVariableAccessRestricted(true);
            try {
                context.lookupVariable(name);
                Assert.fail("Expected variable to be refused: " + name);
            } catch (final EvaluationException e) {
                Assert.assertTrue(e.getMessage(), e.getMessage().contains("forbidden in this context"));
            }
        }
    }


    private static boolean isRefused(final ThymeleafEvaluationContext context, final String type) {
        try {
            context.getTypeLocator().findType(type);
            return false;
        } catch (final EvaluationException e) {
            return e.getMessage().contains("forbidden");
        }
    }


}
