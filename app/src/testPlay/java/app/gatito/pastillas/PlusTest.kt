package app.gatito.pastillas

import org.junit.Assert.*
import org.junit.Test

class PlusTest {
    @Test fun unCodigoCualquieraNoAbrePlus() = listOf("", " ", "plus", "AAAAA-AAAAA-AAAAA-AAAAA-AAAAA").forEach { assertFalse(it, opensPlus(it)) }
}
