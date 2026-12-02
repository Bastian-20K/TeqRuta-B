package com.example.teqruta_b

import com.example.teqruta_b.data.repository.MAX_BOLETA_BYTES
import com.example.teqruta_b.data.repository.MAX_BOLETA_LADO
import com.example.teqruta_b.data.repository.MAX_BOLETA_PIXELES
import com.example.teqruta_b.data.repository.calcularMuestra
import com.example.teqruta_b.data.repository.validarLimitesBoleta
import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BoletaProcesamientoTest {
    @Test
    fun calculaReduccionParaRespetarDimensionesYPixeles() {
        assertEquals(1, calcularMuestra(2000, 3000))
        val muestra = calcularMuestra(12000, 9000)
        assertTrue(12000 / muestra <= MAX_BOLETA_LADO)
        assertTrue(9000 / muestra <= MAX_BOLETA_LADO)
        assertTrue((12000L / muestra) * (9000L / muestra) <= MAX_BOLETA_PIXELES)
        assertEquals(2L * 1024 * 1024, MAX_BOLETA_BYTES)
        assertTrue(validarLimitesBoleta(4000, 2000, MAX_BOLETA_BYTES))
        assertFalse(validarLimitesBoleta(4097, 100, 1000))
        assertFalse(validarLimitesBoleta(4000, 2001, 1000))
        assertFalse(validarLimitesBoleta(100, 100, MAX_BOLETA_BYTES + 1))
    }
}
