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


public class Cve202640477TypeReferenceTest {


    // Test written by us: upstream asserts this through ExpressionUtils internals 3.0.15 does not have
    @Test
    public void testTypeReferencesRefusedOgnl() throws Exception {
        final String[] blocked = new String[] {
                "com.zaxxer.hikari.X", "com.fasterxml.jackson.X", "tools.jackson.X",
                "org.apache.tomcat.jdbc.X", "org.apache.commons.dbcp2.X",
                "org.apache.commons.lang.reflect.X", "org.apache.commons.lang3.reflect.X",
                "org.springframework.core.X" };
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
