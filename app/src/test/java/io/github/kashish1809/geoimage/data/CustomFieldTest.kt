package io.github.kashish1809.geoimage.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CustomFieldTest {

    @Test
    fun aFieldReadsAsLabelAndValue() {
        assertEquals("Project: Office Tower", CustomField("Project", " Office Tower ").line)
        assertEquals("Office Tower", CustomField("", "Office Tower").line)
    }

    @Test
    fun anEmptyOrHiddenFieldDrawsNothing() {
        assertEquals("", CustomField("Project", "  ").line)
        assertEquals("", CustomField("Project", "Office Tower", enabled = false).line)
    }

    @Test
    fun fieldsSurviveBeingSavedAndReadBack() {
        val fields = listOf(
            CustomField("Project", "Office Tower"),
            CustomField("", "No label here"),
            CustomField("Employee ID", "E-104", enabled = false),
        )
        assertEquals(fields, CustomField.decode(CustomField.encode(fields)))
    }

    @Test
    fun tabsAndLineBreaksDoNotSplitAField() {
        val saved = CustomField.encode(listOf(CustomField("Site\tA", "Line one\nline two")))
        assertEquals(listOf(CustomField("Site A", "Line one line two")), CustomField.decode(saved))
    }

    @Test
    fun nothingSavedMeansNoFields() {
        assertEquals(emptyList<CustomField>(), CustomField.decode(null))
        assertEquals(emptyList<CustomField>(), CustomField.decode(""))
    }

    @Test
    fun atMostFiveFieldsAreRead() {
        val many = (1..8).map { CustomField("Field $it", "Value $it") }
        assertEquals(CustomField.MAX, CustomField.decode(CustomField.encode(many)).size)
    }
}
