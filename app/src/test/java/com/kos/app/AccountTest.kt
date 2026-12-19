package com.kos.app

import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountTest {
    private fun read(text: String) = Properties().apply { load(text.byteInputStream(Charsets.ISO_8859_1)) }

    @Test fun laContrasenaVuelveIgualConCualquierSimbolo() {
        val odd = "#a\\b=c:d!e ñ€\"'"
        val values = read(accountText("", "pepe", odd))
        assertEquals("pepe", values.getProperty("ssid"))
        assertEquals(odd, values.getProperty("sspassword"))
    }

    @Test fun cambiarLaCuentaRespetaLoDemasDelArchivo() {
        val text = accountText("# mío\ndevid=x\nssid = viejo\nsspassword:vieja\n", "nuevo", "clave")
        assertTrue(text.startsWith("# mío\ndevid=x\n"))
        assertFalse("viej" in text)
        assertEquals("nuevo", read(text).getProperty("ssid"))
        assertEquals("# mío\ndevid=x\n", accountText(text, "", ""))
    }

    @Test fun tecladoDeCuentaEscribeTalCual() {
        val picker = Picker(Pick.SsPassword, "pepe", "", emptyList(), emptySet())
        picker.type(10)
        picker.space()
        picker.type(10)
        picker.space()
        picker.type(0)
        assertEquals("qQ@", picker.text)
        assertEquals("••@", picker.display())
        assertEquals(KEY_ROWS.length, KEY_SYMBOLS.length)
    }
}
