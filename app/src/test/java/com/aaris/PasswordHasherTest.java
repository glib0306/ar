package com.aaris;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.aaris.security.PasswordHasher;

import org.junit.Test;

public class PasswordHasherTest {
    @Test
    public void verifiesCorrectAndRejectsWrong() {
        String h = PasswordHasher.hash("field2026".toCharArray());
        assertTrue(h.startsWith("pbkdf2$120000$"));
        assertTrue(PasswordHasher.verify("field2026".toCharArray(), h));
        assertFalse(PasswordHasher.verify("field2027".toCharArray(), h));
    }

    @Test
    public void saltMakesHashesDiffer() {
        assertNotEquals(PasswordHasher.hash("same1234".toCharArray()), PasswordHasher.hash("same1234".toCharArray()));
    }

    @Test
    public void rejectsMalformedStoredValues() {
        assertFalse(PasswordHasher.verify("x".toCharArray(), null));
        assertFalse(PasswordHasher.verify("x".toCharArray(), "plain"));
        assertFalse(PasswordHasher.verify("x".toCharArray(), "pbkdf2$1$AA==$AA=="));
        assertFalse(PasswordHasher.verify("x".toCharArray(), "pbkdf2$120000$!!$??"));
    }
}
