package com.example.ai

import com.example.model.DefaultExpenseItems
import com.example.model.MaterialTypes
import com.example.pdf.PartyLedgerPdfGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class OnDeviceLedgerOcrParserTest {

    @Test
    fun parsesRakeshHindiTabularLedgerPdfAccurately() {
        val rakeshOcrLines = listOf(
            "खा ता वि वरण — रा केश",
            "मा ल आपूर्ति एवं जमा रा शि (PhonePe व Cash) का वि वरण",
            "दि नां क मा ल का वि वरण वजन × भा व कुल रा शि (₹) जमा वि वरण (मा ध्यम एवं रा शि )",
            "4-11-2026 सफेद डस्ट 44.710 × 700 31,297 PhonePe ₹ 14,000",
            "Cash (नकद) ₹ 16,500",
            "11-11-26 20 mm 46.640 × 780 36,379 Cash (नकद) ₹ 37,000",
            "नि ला डस्ट 53.790 × 500 26,895 Cash (नकद) ₹ 21,700",
            "PhonePe ₹ 5,000",
            "12-11-26 सफेद डस्ट 46.330 × 700 32,431 Cash (नकद) ₹ 20,000",
            "20 mm 50.840 × 780 39,655 Cash (नकद) ₹ 20,000",
            "18-11-26 नि ला डस्ट 52.470 × 500 26,235 Cash (नकद) ₹ 20,000",
            "PhonePe ₹ 10,000",
            "21-11-26 20 mm 47.560 × 780 37,096 Cash (नकद) ₹ 18,000",
            "PhonePe ₹ 18,000",
            "25-11-26 सफेद डस्ट 51.530 × 700 36,071 Cash (नकद) ₹ 25,000",
            "30-11-26 नि ला डस्ट 53.940 × 500 26,970 Cash (नकद) ₹ 40,000",
            "20 mm 52.840 × 780 41,215 PhonePe ₹ 15,000",
            "2-12-26 नि ला डस्ट 54.380 × 500 27,190 PhonePe ₹ 30,000",
            "Cash (नकद) ₹ 20,000",
            "कुल यो ग (2-12-26 तक) ₹ 3,61,434 कुल जमा : ₹ 3,30,200",
            "बका या रा शि (Balance): ₹ 31,234",
            "3-12-26 सफेद डस्ट 50.070 × 700 (नी चे 750",
            "अंकि त)",
            "35,049 PhonePe ₹ 30,000",
            "कुल मा ल रा शि (3-12-",
            "26 सहि त)",
            "₹",
            "3,96,483",
            "कुल जमा (PhonePe: ₹ 1,22,000 +",
            "Cash: ₹ 2,38,200)",
            "₹",
            "3,60,200",
            "शेष",
            "बका या",
            "₹",
            "36,283",
            "रा केश — खा ता वि वरण Page 1 of 1"
        )

        val result = OnDeviceLedgerOcrParser.parseLines(
            rawLines = rakeshOcrLines,
            expenseItems = DefaultExpenseItems.INITIAL,
            hadBitmap = true
        )

        assertEquals("राकेश", result.detectedPartyName)
        assertEquals(12, result.bhadaEntries.size)
        assertEquals(396483.0, result.totalBilledAmount, 0.5)

        assertEquals(17, result.paymentsReceived.size)
        assertEquals(360200.0, result.totalReceivedAmount, 0.5)

        val upiTotal = result.paymentsReceived.filter { it.mode == "UPI" }.sumOf { it.amount }
        val cashTotal = result.paymentsReceived.filter { it.mode == "Cash" }.sumOf { it.amount }
        assertEquals(122000.0, upiTotal, 0.5)
        assertEquals(238200.0, cashTotal, 0.5)

        val balance = result.totalBilledAmount - result.totalReceivedAmount
        assertEquals(36283.0, balance, 0.5)

        // Check materials and dates on key rows
        assertEquals(MaterialTypes.SAFED_DUST, result.bhadaEntries[0].materialType)
        assertEquals("2026-11-04", result.bhadaEntries[0].dateIso)
        assertEquals(44.710, result.bhadaEntries[0].weightTons, 0.001)
        assertEquals(700.0, result.bhadaEntries[0].ratePerTon, 0.01)

        assertEquals(MaterialTypes.MM_20, result.bhadaEntries[1].materialType)
        assertEquals("2026-11-11", result.bhadaEntries[1].dateIso)

        assertEquals(MaterialTypes.NILI_DUST, result.bhadaEntries[2].materialType)
        assertEquals("2026-11-11", result.bhadaEntries[2].dateIso)

        assertEquals(MaterialTypes.SAFED_DUST, result.bhadaEntries.last().materialType)
        assertEquals("2026-12-03", result.bhadaEntries.last().dateIso)
        assertEquals(35049.0, result.bhadaEntries.last().amount, 0.5)

        assertEquals(0, result.entries.size)
    }

    @Test
    fun formatsIndianNumbersCorrectlyForPartyLedgerPdf() {
        assertEquals("3,96,483", PartyLedgerPdfGenerator.formatIndianNumber(396483.0))
        assertEquals("3,60,200", PartyLedgerPdfGenerator.formatIndianNumber(360200.0))
        assertEquals("36,283", PartyLedgerPdfGenerator.formatIndianNumber(36283.0))
        assertEquals("5,000", PartyLedgerPdfGenerator.formatIndianNumber(5000.0))
        assertEquals("750", PartyLedgerPdfGenerator.formatIndianNumber(750.0))
    }
}
