package com.example

import com.example.data.model.AppConstants
import com.example.data.model.LetterSubmission
import com.example.util.LetterPdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun domicileStatement_alwaysIncludesKelurahanSuffix() {
        val withStreet = LetterSubmission(
            serviceCode = "F.11",
            lingkungan = "Cimenyan I",
            rw = "001",
            rt = "002",
            formData = mapOf("alamat_detail" to "Jl. Tentara Pelajar No. 12"),
        )
        val stmtWithStreet = LetterPdfGenerator.formatDomicileResidenceStatement(withStreet)
        assertTrue(stmtWithStreet.contains("Jl. Tentara Pelajar No. 12"))
        assertTrue(stmtWithStreet.contains("Lingkungan Cimenyan I RT 002 / RW 001"))
        assertTrue(stmtWithStreet.endsWith("${AppConstants.ADDRESS_SUFFIX}."))

        val withoutStreet = LetterSubmission(
            serviceCode = "F.11",
            lingkungan = "Sukarame",
            rw = "011",
            rt = "003",
        )
        val stmtWithoutStreet = LetterPdfGenerator.formatDomicileResidenceStatement(withoutStreet)
        assertTrue(stmtWithoutStreet.contains("Lingkungan Sukarame RT 003 / RW 011"))
        assertTrue(stmtWithoutStreet.endsWith("${AppConstants.ADDRESS_SUFFIX}."))

        val emptyAddress = LetterSubmission(serviceCode = "F.11")
        val stmtEmpty = LetterPdfGenerator.formatDomicileResidenceStatement(emptyAddress)
        assertTrue(stmtEmpty.endsWith("${AppConstants.ADDRESS_SUFFIX}."))
    }

    @Test
    fun formatKtpAddress_mergesSeparatedFieldsCleanly() {
        val merged = AppConstants.formatKtpAddress(
            dusun = "Dusun Babaran",
            rt = "016",
            rw = "22",
            desaKelurahan = "Desa Madura",
            kecamatan = "Kecamatan Muludan",
            kabKota = "Kabupaten Ciamis",
        )
        assertEquals(
            "Dusun Babaran RT 016 RW 22\nDesa Madura, Kecamatan Muludan Kabupaten Ciamis",
            merged,
        )

        val prefixedRtRw = AppConstants.formatKtpAddress(
            dusun = "Lingkungan Cimenyan I",
            rt = "RT 001",
            rw = "RW 002",
            desaKelurahan = "Kelurahan Mekarsari",
            kecamatan = "Kecamatan Banjar",
            kabKota = "Kota Banjar",
        )
        assertEquals(
            "Lingkungan Cimenyan I RT 001 RW 002\nKelurahan Mekarsari, Kecamatan Banjar Kota Banjar",
            prefixedRtRw,
        )

        val empty = AppConstants.formatKtpAddress("", "", "", "", "", "")
        assertEquals("", empty)
    }
}
