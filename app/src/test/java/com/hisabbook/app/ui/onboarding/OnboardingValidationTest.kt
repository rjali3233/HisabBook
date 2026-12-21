package com.hisabbook.app.ui.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingValidationTest {
    @Test fun blankNameIsInvalid() {
        assertFalse(OnboardingValidation.isValidName(""))
        assertFalse(OnboardingValidation.isValidName("   "))
    }

    @Test fun nameIsTrimmedAndCollapsed() {
        assertEquals("Ali General Store", OnboardingValidation.cleanName("  Ali   General  Store "))
    }

    @Test fun tooLongNameIsInvalid() {
        assertFalse(OnboardingValidation.isValidName("a".repeat(OnboardingValidation.MAX_NAME_LENGTH + 1)))
        assertTrue(OnboardingValidation.isValidName("a".repeat(OnboardingValidation.MAX_NAME_LENGTH)))
    }

    @Test fun blankPhoneIsValidBecauseOptional() {
        assertTrue(OnboardingValidation.isValidPhone(""))
    }

    @Test fun pakistaniPhoneFormatsAreValid() {
        assertTrue(OnboardingValidation.isValidPhone("0300-1234567"))
        assertTrue(OnboardingValidation.isValidPhone("+92 300 1234567"))
        assertEquals("03001234567", OnboardingValidation.normalizePhone("0300-1234567"))
    }

    @Test fun shortOrLetterPhoneIsInvalid() {
        assertFalse(OnboardingValidation.isValidPhone("123"))
        assertFalse(OnboardingValidation.isValidPhone("abcdefghij"))
    }

    @Test fun urduDigitsAreNormalized() {
        assertEquals("03001234567", OnboardingValidation.normalizePhone("٠٣٠٠١٢٣٤٥٦٧"))
        assertTrue(OnboardingValidation.isValidPhone("٠٣٠٠١٢٣٤٥٦٧"))
    }
}
