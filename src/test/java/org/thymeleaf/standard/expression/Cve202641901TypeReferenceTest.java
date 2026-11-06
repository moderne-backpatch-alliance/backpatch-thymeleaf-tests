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
package org.thymeleaf.standard.expression;

import org.junit.Assert;
import org.junit.Test;
import org.thymeleaf.exceptions.TemplateProcessingException;


public class Cve202641901TypeReferenceTest {


    // Upstream's ExpressionUtilsTest additions for the prefixes this fix adds (thymeleaf/thymeleaf@8af2373885),
    // through the OGNL class resolver. Assertions on 3.1-only lists and methods are not ported.
    @Test
    public void testTypeReferencesRefusedOgnl() throws Exception {
        final String[] blocked = new String[] {
                "groovy.X", "io.netty.X", "kotlin.X", "org.apache.logging.X", "org.codehaus.groovy.X",
                "org.eclipse.jetty.X", "org.glassfish.X", "org.jboss.X", "org.jetbrains.kotlin.X", "org.jruby.X",
                "org.junit.X", "org.mortbay.jetty.X", "org.python.X", "org.springframework.X", "scala.X" };
        for (final String type : blocked) {
            Assert.assertTrue(type, isRefused(type));
        }
        Assert.assertFalse(isRefused("com.whatever.X"));
        Assert.assertFalse(isRefused("org.thymeleaf.X"));
    }


    private static boolean isRefused(final String type) throws Exception {
        try {
            new OGNLVariableExpressionEvaluator.ThymeleafACLClassResolver().classForName(type, null);
            return false;
        } catch (final TemplateProcessingException e) {
            return true;
        } catch (final ClassNotFoundException e) {
            return false;
        }
    }


}
