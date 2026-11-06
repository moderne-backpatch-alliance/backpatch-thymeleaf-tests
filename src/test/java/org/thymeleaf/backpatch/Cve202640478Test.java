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
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;

import org.junit.Assert;
import org.junit.Test;
import org.mockito.Mockito;
import org.thymeleaf.dialect.IDialect;
import org.thymeleaf.engine.TestMockServletUtil;
import org.thymeleaf.exceptions.TemplateProcessingException;
import org.thymeleaf.spring5.util.SpringRequestUtils;
import org.thymeleaf.spring5.util.SpringStandardExpressionUtils;
import org.thymeleaf.testing.templateengine.context.web.SpringWebProcessingContextBuilder;
import org.thymeleaf.testing.templateengine.engine.TestExecutor;
import org.thymeleaf.tests.util.SpringSpecificVersionUtils;
import org.thymeleaf.tests.util.TestExecutorFactory;


public class Cve202640478Test {


    // Upstream's instancestaticrestrictions40-43 (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testBeanReferencesRefusedInTemplates() throws Exception {
        final SpringWebProcessingContextBuilder contextBuilder = new SpringWebProcessingContextBuilder();
        contextBuilder.setApplicationContextConfigLocation(null);
        final TestExecutor executor = TestExecutorFactory.createTestExecutor();
        executor.setProcessingContextBuilder(contextBuilder);
        executor.setDialects(Arrays.asList(new IDialect[] { SpringSpecificVersionUtils.createSpringStandardDialectInstance()}));
        executor.execute("classpath:templateengine/backpatch/cve202640478");
        Assert.assertTrue(executor.isAllOK());
    }


    // Upstream's SpringStandardExpressionUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testBeanReferencesDetected() {
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam("@a"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam(" a @a"));
        Assert.assertTrue(SpringStandardExpressionUtils.containsSpELInstantiationOrStaticOrParam(" a+@a"));
    }


    // Upstream's SpringRequestUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testPreprocessingInViewNameAndParameter() {
        assertRefused("Some __e__ other", mockRequest("a/e", "p0", "Some __e__ other"));
    }


    // Upstream's SpringRequestUtilsTest additions (thymeleaf/thymeleaf@fc17ebbcd)
    @Test
    public void testLiteralSubstitutionInViewNameAndParameter() {
        assertRefused("Some |e| other", mockRequest("a/e", "p0", "Some |e| other"));
    }


    // Test written by us
    @Test
    public void testExpressionInCookie() {
        final HttpServletRequest request = mockRequest("a/e");
        Mockito.when(request.getCookies()).thenReturn(new Cookie[] { new Cookie("c0", "${lala} :: le") });
        assertRefused("${lala} :: le", request);
    }


    // Test written by us
    @Test
    public void testExpressionInHeader() {
        final HttpServletRequest request = mockRequest("a/e");
        Mockito.when(request.getHeaderNames()).thenReturn(Collections.enumeration(Collections.singletonList("h0")));
        Mockito.when(request.getHeaders("h0")).thenReturn(Collections.enumeration(Collections.singletonList("${lala} :: le")));
        assertRefused("${lala} :: le", request);
    }


    // Test written by us: a cookie or header that does not appear in the view name stays allowed
    @Test
    public void testUnrelatedCookieAndHeaderAllowed() {
        final HttpServletRequest request = mockRequest("a/e");
        Mockito.when(request.getCookies()).thenReturn(new Cookie[] { new Cookie("c0", "${other}") });
        Mockito.when(request.getHeaderNames()).thenReturn(Collections.enumeration(Collections.singletonList("h0")));
        Mockito.when(request.getHeaders("h0")).thenReturn(Collections.enumeration(Collections.singletonList("${other}")));
        SpringRequestUtils.checkViewNameNotInRequest("${lala} :: le", request);
    }


    private static void assertRefused(final String viewName, final HttpServletRequest request) {
        try {
            SpringRequestUtils.checkViewNameNotInRequest(viewName, request);
            Assert.fail("Expected view name to be refused: " + viewName);
        } catch (final TemplateProcessingException e) {
            Assert.assertTrue(e.getMessage(), e.getMessage().contains("forbidden"));
        }
    }


    private static HttpServletRequest mockRequest(final String path, final String... params) {
        final Map<String,String[]> paramsMap = new HashMap<String,String[]>();
        for (int i = 0; i + 1 < params.length; i += 2) {
            paramsMap.put(params[i], new String[] { params[i + 1] });
        }
        return TestMockServletUtil.createHttpServletRequest(path, null, null, paramsMap, null);
    }


}
