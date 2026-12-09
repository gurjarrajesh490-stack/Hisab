package com.example.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnDeviceLedgerOcrParserTest {

    private fun box(text: String, left: Int, top: Int, width: Int = 90, height: Int = 24): OcrWordBox {
        return OcrWordBox(
            text = text,
            left = left,
            top = top,
            right = left + width,
            bottom = top + height
        )
    }

    /**
     * Simulates the exact 5-column PDF layout of Rakesh's Khata Vivaran (DOC-20261209-WA0002):
     *   खाता विवरण — राकेश
     *   दिनांक | माल का विवरण | वजन × भाव | कुल राशि (₹) | जमा विवरण (माध्यम एवं राशि)
     * Including:
     * - PhonePe ₹ 7 (small single-digit amount)
     * - 3 stacked payment lines on 11-11-2026 (PhonePe 5,000 + Cash 21,700 + Cash 37,000)
     * - Payment-only "जमा प्राप्त" rows on 18-11-2026 and 21-11-2026 (must NOT invent phantom trips!)
     * - Two stacked trips on 30-11-2026 (41,215 + 26,970)
     * - 2-12-2026 (27,190 + Cash 20,000 + PhonePe 30,000)
     * - 3-box summary footer (कुल माल राशि 2,73,826 | कुल जमा 3,06,207 | एडवांस जमा 32,381)
     */
    @Test
    fun parseRakeshFiveColumnPdf_matchesAllTripsPaymentsAndTotals() {
        val boxes = mutableListOf<OcrWordBox>()

        // Title & subtitle
        boxes += box("खाता", 60, 60, 70, 32)
        boxes += box("विवरण", 136, 60, 82, 32)
        boxes += box("—", 224, 60, 26, 32)
        boxes += box("राकेश", 256, 60, 85, 32)
        boxes += box("माल आपूर्ति एवं जमा राशि (PhonePe व Cash) का विवरण • BALAJI TRANSPORT COMPANY", 60, 102, 740, 20)

        // 5-column Navy Header (x layout on 1100px wide page)
        // Col1 Date: 60..190, Col2 Material: 200..380, Col3 Wt×Rate: 400..590, Col4 Amount: 620..735, Col5 Payment: 755..1060
        boxes += box("दिनांक", 68, 150, 70, 24)
        boxes += box("माल", 205, 150, 38, 24)
        boxes += box("का", 248, 150, 24, 24)
        boxes += box("विवरण", 276, 150, 62, 24)
        boxes += box("वजन", 410, 150, 44, 24)
        boxes += box("×", 458, 150, 16, 24)
        boxes += box("भाव", 478, 150, 44, 24)
        boxes += box("कुल", 632, 150, 36, 24)
        boxes += box("राशि", 672, 150, 42, 24)
        boxes += box("(₹)", 718, 150, 26, 24)
        boxes += box("जमा", 760, 150, 40, 24)
        boxes += box("विवरण", 804, 150, 56, 24)
        boxes += box("(माध्यम", 864, 150, 64, 24)
        boxes += box("एवं", 932, 150, 30, 24)
        boxes += box("राशि)", 966, 150, 50, 24)

        // Row 1: 4-11-2026 | सफेद डस्ट | 44.710 × 700 | 31,297 | Cash (नकद) ₹ 16,500 + PhonePe ₹ 7
        boxes += box("4-11-2026", 68, 200, 105)
        boxes += box("सफेद", 205, 200, 50)
        boxes += box("डस्ट", 260, 200, 44)
        boxes += box("44.710", 410, 200, 68)
        boxes += box("×", 482, 200, 16)
        boxes += box("700", 502, 200, 42)
        boxes += box("31,297", 664, 200, 70)
        boxes += box("Cash", 760, 200, 48)
        boxes += box("(नकद)", 812, 200, 56)
        boxes += box("₹", 974, 200, 14)
        boxes += box("16,500", 992, 200, 68)
        // Second stacked payment line on 4-11-2026: PhonePe ₹ 7
        boxes += box("PhonePe", 760, 234, 82)
        boxes += box("₹", 1030, 234, 14)
        boxes += box("7", 1046, 234, 14)

        // Row 2: 11-11-2026 | 20 mm | 46.640 × 780 | 36,379 | PhonePe ₹ 5,000 + Cash ₹ 21,700 + Cash ₹ 37,000
        boxes += box("11-11-2026", 68, 280, 112)
        boxes += box("20", 205, 280, 28)
        boxes += box("mm", 236, 280, 36)
        boxes += box("46.640", 410, 280, 68)
        boxes += box("×", 482, 280, 16)
        boxes += box("780", 502, 280, 42)
        boxes += box("36,379", 664, 280, 70)
        boxes += box("PhonePe", 760, 280, 82)
        boxes += box("₹", 984, 280, 14)
        boxes += box("5,000", 1002, 280, 58)
        boxes += box("Cash", 760, 314, 48)
        boxes += box("(नकद)", 812, 314, 56)
        boxes += box("₹", 974, 314, 14)
        boxes += box("21,700", 992, 314, 68)
        boxes += box("Cash", 760, 348, 48)
        boxes += box("(नकद)", 812, 348, 56)
        boxes += box("₹", 974, 348, 14)
        boxes += box("37,000", 992, 348, 68)

        // Row 3: 12-11-2026 | 20 mm | 50.840 × 780 | 39,655 | Cash ₹ 20,000 + Cash ₹ 20,000
        boxes += box("12-11-2026", 68, 396, 112)
        boxes += box("20", 205, 396, 28)
        boxes += box("mm", 236, 396, 36)
        boxes += box("50.840", 410, 396, 68)
        boxes += box("×", 482, 396, 16)
        boxes += box("780", 502, 396, 42)
        boxes += box("39,655", 664, 396, 70)
        boxes += box("Cash", 760, 396, 48)
        boxes += box("(नकद)", 812, 396, 56)
        boxes += box("₹", 974, 396, 14)
        boxes += box("20,000", 992, 396, 68)
        boxes += box("Cash", 760, 430, 48)
        boxes += box("(नकद)", 812, 430, 56)
        boxes += box("₹", 974, 430, 14)
        boxes += box("20,000", 992, 430, 68)

        // Row 4: 18-11-2026 | जमा प्राप्त | — | — | PhonePe ₹ 10,000 + Cash ₹ 20,000
        boxes += box("18-11-2026", 68, 478, 112)
        boxes += box("जमा", 205, 478, 42)
        boxes += box("प्राप्त", 252, 478, 48)
        boxes += box("—", 410, 478, 22)
        boxes += box("—", 712, 478, 22)
        boxes += box("PhonePe", 760, 478, 82)
        boxes += box("₹", 974, 478, 14)
        boxes += box("10,000", 992, 478, 68)
        boxes += box("Cash", 760, 512, 48)
        boxes += box("(नकद)", 812, 512, 56)
        boxes += box("₹", 974, 512, 14)
        boxes += box("20,000", 992, 512, 68)

        // Row 5: 21-11-2026 | जमा प्राप्त | — | — | PhonePe ₹ 18,000 + Cash ₹ 18,000
        boxes += box("21-11-2026", 68, 560, 112)
        boxes += box("जमा", 205, 560, 42)
        boxes += box("प्राप्त", 252, 560, 48)
        boxes += box("—", 410, 560, 22)
        boxes += box("—", 712, 560, 22)
        boxes += box("PhonePe", 760, 560, 82)
        boxes += box("₹", 974, 560, 14)
        boxes += box("18,000", 992, 560, 68)
        boxes += box("Cash", 760, 594, 48)
        boxes += box("(नकद)", 812, 594, 56)
        boxes += box("₹", 974, 594, 14)
        boxes += box("18,000", 992, 594, 68)

        // Row 6: 25-11-2026 | डस्ट | 51.530 × 700 | 36,071 | Cash ₹ 25,000
        boxes += box("25-11-2026", 68, 642, 112)
        boxes += box("डस्ट", 205, 642, 44)
        boxes += box("51.530", 410, 642, 68)
        boxes += box("×", 482, 642, 16)
        boxes += box("700", 502, 642, 42)
        boxes += box("36,071", 664, 642, 70)
        boxes += box("Cash", 760, 642, 48)
        boxes += box("(नकद)", 812, 642, 56)
        boxes += box("₹", 974, 642, 14)
        boxes += box("25,000", 992, 642, 68)

        // Row 7a & 7b: 30-11-2026 (2 trips on same date)
        boxes += box("30-11-2026", 68, 690, 112)
        boxes += box("20", 205, 690, 28)
        boxes += box("mm", 236, 690, 36)
        boxes += box("52.840", 410, 690, 68)
        boxes += box("×", 482, 690, 16)
        boxes += box("780", 502, 690, 42)
        boxes += box("41,215", 664, 690, 70)
        boxes += box("PhonePe", 760, 690, 82)
        boxes += box("₹", 974, 690, 14)
        boxes += box("15,000", 992, 690, 68)

        boxes += box("निला", 205, 738, 44)
        boxes += box("डस्ट", 254, 738, 44)
        boxes += box("53.940", 410, 738, 68)
        boxes += box("×", 482, 738, 16)
        boxes += box("500", 502, 738, 42)
        boxes += box("26,970", 664, 738, 70)
        boxes += box("—", 760, 738, 22)

        // Row 8: 2-12-2026 | निला डस्ट | 54.380 × 500 | 27,190 | Cash ₹ 20,000 + PhonePe ₹ 30,000
        boxes += box("2-12-2026", 68, 786, 105)
        boxes += box("निला", 205, 786, 44)
        boxes += box("डस्ट", 254, 786, 44)
        boxes += box("54.380", 410, 786, 68)
        boxes += box("×", 482, 786, 16)
        boxes += box("500", 502, 786, 42)
        boxes += box("27,190", 664, 786, 70)
        boxes += box("Cash", 760, 786, 48)
        boxes += box("(नकद)", 812, 786, 56)
        boxes += box("₹", 974, 786, 14)
        boxes += box("20,000", 992, 786, 68)
        boxes += box("PhonePe", 760, 820, 82)
        boxes += box("₹", 974, 820, 14)
        boxes += box("30,000", 992, 820, 68)

        // Row 9: 3-12-2026 | सफेद डस्ट | 50.070 × 700 | 35,049 | PhonePe ₹ 30,000
        boxes += box("3-12-2026", 68, 868, 105)
        boxes += box("सफेद", 205, 868, 50)
        boxes += box("डस्ट", 260, 868, 44)
        boxes += box("50.070", 410, 868, 68)
        boxes += box("×", 482, 868, 16)
        boxes += box("700", 502, 868, 42)
        boxes += box("35,049", 664, 868, 70)
        boxes += box("PhonePe", 760, 868, 82)
        boxes += box("₹", 974, 868, 14)
        boxes += box("30,000", 992, 868, 68)

        // Bottom 3-box summary footer (MUST BE IGNORED!)
        boxes += box("कुल माल राशि", 68, 940, 120)
        boxes += box("2,73,826", 260, 940, 90)
        boxes += box("कुल जमा (PhonePe/UPI: ₹ 1,08,007 + Cash: ₹ 1,98,200)", 380, 940, 380)
        boxes += box("3,06,207", 770, 940, 90)
        boxes += box("एडवांस जमा", 880, 940, 100)
        boxes += box("32,381", 990, 940, 70)

        val result = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll", "FASTag", "Driver Bhatta")
        )

        assertNotNull("Table parser must recognize 5-column Rakesh PDF", result)
        val res = result!!

        assertEquals("राकेश", res.detectedPartyName)
        assertEquals(8, res.bhadaEntries.size)
        assertEquals(273826.0, res.totalBilledAmount, 1.0)
        assertEquals(16, res.paymentsReceived.size)
        assertEquals(306207.0, res.totalReceivedAmount, 1.0)

        val totalCash = res.paymentsReceived.filter { it.mode.equals("Cash", ignoreCase = true) }.sumOf { it.amount }
        val totalUpi = res.paymentsReceived.filter { it.mode.equals("UPI", ignoreCase = true) }.sumOf { it.amount }
        assertEquals(198200.0, totalCash, 1.0)
        assertEquals(108007.0, totalUpi, 1.0)

        // Verify PhonePe ₹ 7 is captured accurately on 2026-11-04
        val smallUpi = res.paymentsReceived.firstOrNull {
            it.dateIso == "2026-11-04" && it.mode.equals("UPI", ignoreCase = true) && it.amount == 7.0
        }
        assertNotNull("PhonePe ₹ 7 on 4-11-2026 must be parsed!", smallUpi)

        // Verify NO phantom bhada entries on 18-11-2026 or 21-11-2026 ("जमा प्राप्त" rows)
        assertTrue(res.bhadaEntries.none { it.dateIso == "2026-11-18" || it.dateIso == "2026-11-21" })

        // Verify 2 trips on 30-11-2026
        val nov30Trips = res.bhadaEntries.filter { it.dateIso == "2026-11-30" }
        assertEquals(2, nov30Trips.size)
        assertEquals(68185.0, nov30Trips.sumOf { it.amount }, 1.0)

        // Verify 2-12-2026 trip amount is 27,190 (NOT 30,000!)
        val dec2Trip = res.bhadaEntries.firstOrNull { it.dateIso == "2026-12-02" }
        assertNotNull(dec2Trip)
        assertEquals(27190.0, dec2Trip!!.amount, 1.0)
    }

    @Test
    fun parseMessyOcr_garbledRupeeAndVerticalJitter_stillCapturesAllPayments() {
        val boxes = listOf(
            box("खाता विवरण — राकेश", 60, 50, 260, 30),
            box("दिनांक", 68, 120, 70, 24),
            box("माल का विवरण", 205, 120, 140, 24),
            box("वजन × भाव", 410, 120, 120, 24),
            box("कुल राशि (₹)", 632, 120, 110, 24),
            box("जमा विवरण", 760, 120, 140, 24),
            // Row with slight y-jitter between left label and right amount + garbled rupee glyph "7 21,700"
            box("11-11-2026", 68, 170, 110),
            box("20 mm", 205, 170, 68),
            box("46.640 × 780", 410, 170, 130),
            box("36,379", 664, 170, 70),
            box("PhonePe", 760, 170, 82),
            box("5,000", 996, 176, 62), // 6px vertical jitter
            box("Cash (नकद)", 760, 206, 108),
            box("7", 974, 212, 14), // OCR misread ₹ as 7
            box("21,700", 992, 212, 68),
            box("PhonePe", 760, 244, 82),
            box("₹", 1030, 248, 14),
            box("7", 1046, 248, 14) // Real ₹ 7 payment!
        )

        val res = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll")
        )
        assertNotNull(res)
        assertEquals("राकेश", res!!.detectedPartyName)
        assertEquals(1, res.bhadaEntries.size)
        assertEquals(36379.0, res.totalBilledAmount, 1.0)
        assertEquals(3, res.paymentsReceived.size)
        assertEquals(26707.0, res.totalReceivedAmount, 1.0)
    }

    @Test
    fun parseHeaderWithoutDash_stillDetectsPartyName() {
        val boxes = listOf(
            box("खाता", 60, 50, 70, 30),
            box("विवरण", 136, 50, 82, 30),
            box("मुकेश", 226, 50, 80, 30),
            box("दिनांक", 68, 120, 70, 24),
            box("माल का विवरण", 205, 120, 140, 24),
            box("वजन × भाव", 410, 120, 120, 24),
            box("कुल राशि (₹)", 632, 120, 110, 24),
            box("जमा विवरण", 760, 120, 140, 24),
            box("4-11-2026", 68, 170, 105),
            box("डस्ट", 205, 170, 60),
            box("40.000 × 700", 410, 170, 130),
            box("28,000", 664, 170, 70),
            box("Cash", 760, 170, 48),
            box("₹ 10,000", 980, 170, 80)
        )

        val res = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll", "FASTag", "Driver Bhatta")
        )
        assertNotNull(res)
        assertEquals("मुकेश", res!!.detectedPartyName)
        assertEquals(1, res.bhadaEntries.size)
        assertEquals(28000.0, res.totalBilledAmount, 1.0)
        assertEquals(1, res.paymentsReceived.size)
        assertEquals(10000.0, res.totalReceivedAmount, 1.0)
    }

    /**
     * Exact regression test for the user's real PDF "राकेश खाता विवरण (Rakesh Ledger) (1).pdf":
     * - Spaced Devanagari title: "खा ता वि वरण — रा केश"
     * - Tightly stacked 2-line payment cells (only 16px vertical spacing between top & bottom lines —
     *   previously caused clusterBoxesIntoRows to merge both lines and drop ₹1,03,700!)
     * - Mid-table subtotal "कुल योग (2-12-26 तक)" + "बकाया राशि (Balance): ₹ 31,234"
     * - Post-subtotal row on 3-12-26 ("50.070 × 700 (नीचे 750 अंकित)" = 35,049 + PhonePe 30,000)
     * - Exact totals: 12 trips = ₹ 3,96,483 | 17 जमा = ₹ 3,60,200 (Cash ₹ 2,38,200 + PhonePe ₹ 1,22,000) | Balance ₹ 36,283
     */
    @Test
    fun parseRakeshLedgerOne_tightlyStackedCashAndPhonePe_capturesAll17PaymentsAnd360200() {
        val boxes = mutableListOf<OcrWordBox>()

        // Spaced Devanagari title without solid words
        boxes += box("खा", 60, 40, 26, 26)
        boxes += box("ता", 90, 40, 24, 26)
        boxes += box("वि", 122, 40, 22, 26)
        boxes += box("वरण", 148, 40, 44, 26)
        boxes += box("—", 198, 40, 20, 26)
        boxes += box("रा", 224, 40, 22, 26)
        boxes += box("केश", 250, 40, 36, 26)

        // Header row (5 columns)
        boxes += box("दि", 68, 100, 22, 22)
        boxes += box("नां", 92, 100, 22, 22)
        boxes += box("क", 116, 100, 18, 22)
        boxes += box("मा", 205, 100, 24, 22)
        boxes += box("ल", 232, 100, 18, 22)
        boxes += box("का", 256, 100, 22, 22)
        boxes += box("विवरण", 282, 100, 56, 22)
        boxes += box("वजन", 410, 100, 44, 22)
        boxes += box("×", 458, 100, 14, 22)
        boxes += box("भाव", 476, 100, 42, 22)
        boxes += box("कुल", 630, 100, 36, 22)
        boxes += box("राशि", 670, 100, 42, 22)
        boxes += box("(₹)", 716, 100, 24, 22)
        boxes += box("जमा", 760, 100, 40, 22)
        boxes += box("विवरण", 804, 100, 56, 22)

        fun addTripRow(
            y: Int,
            date: String?,
            mat: String,
            wtRate: String,
            amt: String,
            payTop: Pair<String, String>?,
            payBottom: Pair<String, String>? = null
        ) {
            if (date != null) boxes += box(date, 68, y, 96, 20)
            boxes += box(mat, 205, y, 120, 20)
            boxes += box(wtRate, 410, y, 140, 20)
            boxes += box(amt, 664, y, 70, 20)
            if (payTop != null) {
                boxes += box(payTop.first, 760, y - 6, 110, 18)
                boxes += box(payTop.second, 960, y - 6, 90, 18)
            }
            if (payBottom != null) {
                // Tightly spaced ONLY 16px below payTop!
                boxes += box(payBottom.first, 760, y + 10, 110, 18)
                boxes += box(payBottom.second, 960, y + 10, 90, 18)
            }
        }

        // All 12 trips + all 17 payments from "राकेश खाता विवरण (Rakesh Ledger) (1).pdf"
        addTripRow(160, "4-11-26", "सफेद डस्ट", "44.710 × 700", "31,297", "PhonePe" to "₹ 14,000", "Cash (नकद)" to "₹ 16,500")
        addTripRow(220, "11-11-26", "20 mm", "46.640 × 780", "36,379", "Cash (नकद)" to "₹ 37,000")
        addTripRow(280, null, "नीली डस्ट", "53.790 × 500", "26,895", "Cash (नकद)" to "₹ 21,700", "PhonePe" to "₹ 5,000")
        addTripRow(340, "12-11-26", "नीली डस्ट", "46.330 × 700", "32,431", "Cash (नकद)" to "₹ 20,000")
        addTripRow(400, null, "20 mm", "50.840 × 780", "39,655", "Cash (नकद)" to "₹ 20,000")
        addTripRow(460, "18-11-26", "नीली डस्ट", "52.470 × 500", "26,235", "Cash (नकद)" to "₹ 20,000", "PhonePe" to "₹ 10,000")
        addTripRow(520, "21-11-26", "सफेद डस्ट", "52.995 × 700", "37,096", "Cash (नकद)" to "₹ 18,000", "PhonePe" to "₹ 18,000")
        addTripRow(580, "25-11-26", "सफेद डस्ट", "51.530 × 700", "36,071", "Cash (नकद)" to "₹ 25,000")
        addTripRow(640, "30-11-26", "नीली डस्ट", "53.940 × 500", "26,970", "Cash (नकद)" to "₹ 40,000")
        addTripRow(700, null, "20 mm", "52.840 × 780", "41,215", "PhonePe" to "₹ 15,000")
        addTripRow(760, "2-12-26", "नीली डस्ट", "54.380 × 500", "27,190", "PhonePe" to "₹ 30,000", "Cash (नकद)" to "₹ 20,000")

        // Mid-table subtotal rows (MUST NOT stop parsing the 3-12-26 row below!)
        boxes += box("कुल योग (2-12-26 तक)", 68, 815, 220, 20)
        boxes += box("3,61,434", 664, 815, 80, 20)
        boxes += box("3,30,200", 960, 815, 80, 20)
        boxes += box("बकाया राशि (Balance): ₹ 31,234", 410, 848, 320, 20)

        // Post-subtotal row on 3-12-26
        addTripRow(905, "3-12-26", "सफेद डस्ट", "50.070 × 700 (नीचे 750 अंकित)", "35,049", "PhonePe" to "₹ 30,000")

        // Bottom summary footer
        boxes += box("कुल माल राशि", 68, 975, 130, 20)
        boxes += box("3,96,483", 250, 975, 90, 20)
        boxes += box("कुल जमा (PhonePe: ₹ 1,22,000 + Cash: ₹ 2,38,200)", 380, 975, 360, 20)
        boxes += box("3,60,200", 760, 975, 90, 20)
        boxes += box("शेष बकाया", 880, 975, 90, 20)
        boxes += box("36,283", 980, 975, 70, 20)

        val res = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll", "FASTag", "Driver Bhatta")
        )
        assertNotNull(res)
        val r = res!!
        assertEquals("राकेश", r.detectedPartyName)
        assertEquals(12, r.bhadaEntries.size)
        assertEquals(396483.0, r.totalBilledAmount, 1.0)
        assertEquals(17, r.paymentsReceived.size)
        assertEquals(360200.0, r.totalReceivedAmount, 1.0)

        val cashTotal = r.paymentsReceived.filter { it.mode.equals("Cash", ignoreCase = true) }.sumOf { it.amount }
        val upiTotal = r.paymentsReceived.filter { it.mode.equals("UPI", ignoreCase = true) }.sumOf { it.amount }
        assertEquals(238200.0, cashTotal, 1.0)
        assertEquals(122000.0, upiTotal, 1.0)
        assertEquals(36283.0, r.totalBilledAmount - r.totalReceivedAmount, 1.0)
    }

    /**
     * Exact regression test for User Screenshot 1:
     * Right-aligned header "जमा विवरण (₹)" + Amount-First compound payments:
     *   "14,000 UPI + 16,500 Cash"
     *   "37,000 Cash"
     *   "21,700 Cash + 5,000 UPI"
     *   "20,000 Cash" (x2)
     *   "20,000 Cash + 10,000 UPI"
     *   "18,000 Cash + 18,000 UPI"
     *   "25,000 Cash"
     *   "40,000 Cash"
     *   "15,000 UPI"
     *   "30,000 UPI + 20,000 Cash"
     *   "30,000 UPI"
     * Total Billed = 3,96,483 | Total Paid = 3,60,200 (Cash 2,38,200 + UPI 1,22,000) | Balance = 36,283
     */
    @Test
    fun parseRakeshScreenshotOne_amountFirstUpiPlusCashAndRightAlignedHeader_exact360200() {
        val boxes = mutableListOf<OcrWordBox>()

        // Title
        boxes += box("राकेश खाता विवरण", 60, 40, 260, 28)

        // Header with RIGHT-ALIGNED "जमा विवरण (₹)" (starts at x=910 while row values start at x=775!)
        boxes += box("दिनांक", 68, 100, 70, 22)
        boxes += box("माल का विवरण", 205, 100, 130, 22)
        boxes += box("वजन × भाव", 410, 100, 120, 22)
        boxes += box("कुल राशि (₹)", 635, 100, 100, 22)
        boxes += box("जमा", 910, 100, 42, 22)
        boxes += box("विवरण", 956, 100, 56, 22)
        boxes += box("(₹)", 1016, 100, 28, 22)

        fun addRow(y: Int, date: String?, mat: String, wtRate: String, amt: String, payTokens: List<String>) {
            if (date != null) boxes += box(date, 68, y, 96, 22)
            boxes += box(mat, 205, y, 120, 22)
            boxes += box(wtRate, 410, y, 140, 22)
            boxes += box(amt, 665, y, 70, 22)
            // Right-align payment tokens ending at x=1044 (just like Screenshot 1!)
            val totalW = payTokens.sumOf { (it.length * 10).coerceAtLeast(18) + 8 }
            var curX = 1044 - totalW
            payTokens.forEach { tok ->
                val w = (tok.length * 10).coerceAtLeast(18)
                boxes += box(tok, curX, y, w, 22)
                curX += w + 8
            }
        }

        addRow(160, "4-11-26", "सफेद डस्ट", "44.710 × 700", "31,297", listOf("14,000", "UPI", "+", "16,500", "Cash"))
        addRow(210, "11-11-26", "20 mm", "46.640 × 780", "36,379", listOf("37,000", "Cash"))
        addRow(260, null, "नीली डस्ट", "53.790 × 500", "26,895", listOf("21,700", "Cash", "+", "5,000", "UPI"))
        addRow(310, "12-11-26", "नीली डस्ट", "46.330 × 700", "32,431", listOf("20,000", "Cash"))
        addRow(360, null, "20 mm", "50.840 × 780", "39,655", listOf("20,000", "Cash"))
        addRow(410, "18-11-26", "नीली डस्ट", "52.470 × 500", "26,235", listOf("20,000", "Cash", "+", "10,000", "UPI"))
        addRow(460, "21-11-26", "सफेद डस्ट", "52.995 × 700", "37,096", listOf("18,000", "Cash", "+", "18,000", "UPI"))
        addRow(510, "25-11-26", "सफेद डस्ट", "51.530 × 700", "36,071", listOf("25,000", "Cash"))
        addRow(560, "30-11-26", "नीली डस्ट", "53.940 × 500", "26,970", listOf("40,000", "Cash"))
        addRow(610, null, "20 mm", "52.840 × 780", "41,215", listOf("15,000", "UPI"))
        addRow(660, "2-12-26", "नीली डस्ट", "54.380 × 500", "27,190", listOf("30,000", "UPI", "+", "20,000", "Cash"))
        addRow(710, "3-12-26", "सफेद डस्ट", "50.070 × 700", "35,049", listOf("30,000", "UPI"))

        // Bottom total row
        boxes += box("कुल योग", 68, 765, 90, 22)
        boxes += box("3,96,483", 660, 765, 80, 22)
        boxes += box("3,60,200", 960, 765, 84, 22)

        val res = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll", "FASTag", "Driver Bhatta")
        )
        assertNotNull("Must parse Screenshot 1 layout", res)
        val r = res!!

        assertEquals(12, r.bhadaEntries.size)
        assertEquals(396483.0, r.totalBilledAmount, 1.0)
        assertEquals(17, r.paymentsReceived.size)
        assertEquals(360200.0, r.totalReceivedAmount, 1.0)

        val cashTotal = r.paymentsReceived.filter { it.mode.equals("Cash", ignoreCase = true) }.sumOf { it.amount }
        val upiTotal = r.paymentsReceived.filter { it.mode.equals("UPI", ignoreCase = true) }.sumOf { it.amount }
        assertEquals(238200.0, cashTotal, 1.0)
        assertEquals(122000.0, upiTotal, 1.0)
        assertEquals(36283.0, r.totalBilledAmount - r.totalReceivedAmount, 1.0)

        // Row 1 (4-11-26) MUST have BOTH 14,000 UPI AND 16,500 Cash!
        val nov4Pays = r.paymentsReceived.filter { it.dateIso == "2026-11-04" }
        assertEquals(2, nov4Pays.size)
        assertTrue(nov4Pays.any { it.mode == "UPI" && it.amount == 14000.0 })
        assertTrue(nov4Pays.any { it.mode == "Cash" && it.amount == 16500.0 })
    }

    @Test
    fun parseLineBased_amountFirstUpiPlusCash_capturesBothPayments() {
        val raw = """
            राकेश खाता विवरण
            4-11-26 सफेद डस्ट 44.710 × 700 31,297 14,000 UPI + 16,500 Cash
            18-11-26 नीली डस्ट 52.470 × 500 26,235 20,000 Cash + 10,000 UPI
        """.trimIndent()

        val res = OnDeviceLedgerOcrParser.parseLines(
            rawLines = raw.lines(),
            expenseItems = listOf("Diesel", "Tyre", "Toll"),
            hadBitmap = false
        )
        assertEquals(2, res.bhadaEntries.size)
        assertEquals(57532.0, res.totalBilledAmount, 1.0)
        assertEquals(4, res.paymentsReceived.size)
        assertEquals(60500.0, res.totalReceivedAmount, 1.0)
        val cash = res.paymentsReceived.filter { it.mode == "Cash" }.sumOf { it.amount }
        val upi = res.paymentsReceived.filter { it.mode == "UPI" }.sumOf { it.amount }
        assertEquals(36500.0, cash, 1.0)
        assertEquals(24000.0, upi, 1.0)
    }

    /**
     * Exact regression test for user's "Multi-Party Quantity & Rate Statement.pdf":
     * 7 separate parties inside one table, separate मात्रा (Quantity) & भाव / Rate (₹) columns,
     * wrapped "जमा: 25,000 Cash + \n 15,700 UPI", "जमा: 20,000 Cash | \n शेष: 8,665",
     * "शेष: 29,160" / "शेष: 35,985" balance-only rows (0 payments!), and mid-table party subtotals
     * ("कुल योग (मनोज)" and "कुल योग (महिपाल)") that MUST be ignored without stopping later parties.
     *
     * Expected exact totals across all 7 parties:
     *   - 10 trips = ₹3,42,563
     *   - 9 payments = ₹2,63,900 (Cash ₹2,48,200 + UPI ₹15,700)
     *   - detectedPartyName == "" (multi-party mode)
     */
    @Test
    fun parseMultiPartyStatementPdf_sevenPartiesSeparateQtyAndRate_exactTotalsAndZeroSheshPayments() {
        val boxes = mutableListOf<OcrWordBox>()

        // Document title
        boxes += box("पार्टी अनुसार माल व भाव विवरण", 60, 45, 360, 26)
        boxes += box("माह: नवंबर 2026", 860, 50, 140, 18)

        // 6-column header (with spaced Devanagari OCR tokens as emitted by ML Kit!)
        boxes += box("ता री ख", 68, 108, 70, 20)
        boxes += box("मा ल", 195, 108, 42, 20)
        boxes += box("का", 240, 108, 22, 20)
        boxes += box("प्रका र", 265, 108, 56, 20)
        boxes += box("मा त्रा", 370, 108, 46, 20)
        boxes += box("(Quantity)", 420, 108, 86, 20)
        boxes += box("भा व", 535, 108, 36, 20)
        boxes += box("/", 574, 108, 10, 20)
        boxes += box("Rate", 588, 108, 42, 20)
        boxes += box("(₹)", 598, 130, 28, 18)
        boxes += box("कुल", 690, 108, 32, 20)
        boxes += box("रा शि", 726, 108, 40, 20)
        boxes += box("(₹)", 770, 108, 24, 20)
        boxes += box("जमा", 830, 108, 38, 20)
        boxes += box("/", 872, 108, 10, 20)
        boxes += box("शेष", 886, 108, 32, 20)
        boxes += box("वि वरण", 922, 108, 56, 20)

        fun addPartyBanner(y: Int, text: String) {
            boxes += box(text, 70, y, 220, 20)
        }

        fun addDataRow(
            y: Int,
            date: String,
            mat: String,
            qty: String,
            rate: String,
            amt: String,
            payLine1: String,
            payLine2: String? = null
        ) {
            boxes += box(date, 68, y, 92, 20)
            boxes += box(mat, 195, y, 110, 20)
            boxes += box(qty, 420, y, 64, 20)
            boxes += box(rate, 565, y, 52, 20)
            boxes += box(amt, 710, y, 70, 20)
            boxes += box(payLine1, 825, y, 165, 18)
            if (payLine2 != null) {
                boxes += box(payLine2, 875, y + 22, 115, 18)
            }
        }

        // 1. नरेन्द्र नीमराणा
        addPartyBanner(170, "1. नरेन्द्र नी मरा णा")
        addDataRow(210, "30-11-2026", "सफेद डस्ट", "44.100", "650", "28,665", "जमा: 20,000 Cash |", "शेष: 8,665")

        // 2. आरीफ खान
        addPartyBanner(265, "2. आरी फ खा न")
        addDataRow(305, "3-11-2026", "सफेद डस्ट", "40.560", "1,000", "40,560", "जमा: 25,000 Cash +", "15,700 UPI")

        // 3. मनोज (3 trips + subtotal)
        addPartyBanner(360, "3. मनो ज")
        addDataRow(398, "13-11-2026", "20 + 10 mm", "49.640", "810", "40,208", "जमा: 38,000 Cash")
        addDataRow(435, "22-11-2026", "20 + 10 mm", "49.090", "780", "38,290", "जमा: 41,000 Cash")
        addDataRow(472, "29-11-2026", "नीला डस्ट", "53.400", "540", "28,836", "जमा: 26,000 Cash")
        // Subtotal row for मनोज (MUST ignore and NOT stop parsing!)
        boxes += box("कुल योग (मनोज)", 70, 512, 160, 20)
        boxes += box("1,07,334", 705, 512, 75, 20)
        boxes += box("कुल जमा: 1,05,000 |", 825, 512, 165, 18)
        boxes += box("शेष: 2,334", 885, 534, 100, 18)

        // 4. सन्नी यादव (0 payments — only शेष: 29,160)
        addPartyBanner(575, "4. सन्नी या दव")
        addDataRow(612, "25-11-2026", "20 mm", "48.600", "600", "29,160", "शेष: 29,160")

        // 5. नरेश (0 payments — only शेष: 35,985)
        addPartyBanner(655, "5. नरेश")
        addDataRow(692, "17-11-2026", "सफेद डस्ट", "53.710", "670", "35,985", "शेष: 35,985")

        // 6. नरेश मुसनौता
        addPartyBanner(735, "6. नरेश मुसनौ ता")
        addDataRow(772, "18-11-2026", "सफेद डस्ट", "41.860", "1,030", "43,115", "जमा: 43,200 Cash")

        // 7. महिपाल (2 trips + subtotal)
        addPartyBanner(815, "7. महि पा ल")
        addDataRow(852, "14-11-2026", "सफेद डस्ट", "49.830", "650", "32,389", "जमा: 30,000 Cash")
        addDataRow(889, "14-11-2026", "20 mm", "47.660", "750", "35,745", "जमा: 25,000 Cash")
        boxes += box("कुल योग (महिपाल)", 70, 928, 160, 20)
        boxes += box("68,134", 710, 928, 70, 20)
        boxes += box("कुल जमा: 55,000 |", 825, 928, 165, 18)
        boxes += box("शेष: 13,134", 885, 950, 100, 18)

        val res = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = listOf("Diesel", "Tyre", "Toll")
        )
        assertNotNull("Must parse 7-party statement", res)
        val r = res!!

        // Multi-party mode => top-level detectedPartyName is empty so each entry keeps its own party!
        assertEquals("", r.detectedPartyName)

        // All 7 distinct parties captured in order
        val distinctParties = r.bhadaEntries.map { it.partyName }.distinct()
        assertEquals(7, distinctParties.size)
        assertTrue("Expected नरेन्द्र नीमराणा in $distinctParties", distinctParties.contains("नरेन्द्र नीमराणा"))
        assertTrue("Expected आरीफ खान in $distinctParties", distinctParties.contains("आरीफ खान"))
        assertTrue("Expected मनोज in $distinctParties", distinctParties.contains("मनोज"))
        assertTrue("Expected सन्नी यादव in $distinctParties", distinctParties.contains("सन्नी यादव"))
        assertTrue("Expected नरेश in $distinctParties", distinctParties.contains("नरेश"))
        assertTrue("Expected नरेश मुसनौता in $distinctParties", distinctParties.contains("नरेश मुसनौता"))
        assertTrue("Expected महिपाल in $distinctParties", distinctParties.contains("महिपाल"))

        // Exact overall trip & payment totals (28665+40560+107334+29160+35985+43115+68134 = 352953)
        assertEquals(10, r.bhadaEntries.size)
        assertEquals(352953.0, r.totalBilledAmount, 1.0)
        assertEquals(9, r.paymentsReceived.size)
        assertEquals(263900.0, r.totalReceivedAmount, 1.0)

        val cashTotal = r.paymentsReceived.filter { it.mode.equals("Cash", ignoreCase = true) }.sumOf { it.amount }
        val upiTotal = r.paymentsReceived.filter { it.mode.equals("UPI", ignoreCase = true) }.sumOf { it.amount }
        assertEquals(248200.0, cashTotal, 1.0)
        assertEquals(15700.0, upiTotal, 1.0)

        // Verify आरीफ खान has BOTH 25,000 Cash AND 15,700 UPI
        val arifPays = r.paymentsReceived.filter { it.partyName == "आरीफ खान" }
        assertEquals(2, arifPays.size)
        assertTrue(arifPays.any { it.mode == "Cash" && it.amount == 25000.0 })
        assertTrue(arifPays.any { it.mode == "UPI" && it.amount == 15700.0 })

        // Verify सन्नी यादव & नरेश have 0 payments (शेष must NOT be parsed as payment!)
        assertEquals(0, r.paymentsReceived.count { it.partyName == "सन्नी यादव" })
        assertEquals(0, r.paymentsReceived.count { it.partyName == "नरेश" })

        // Verify मनोज has 3 trips totaling 1,07,334 (with "20 + 10 mm") and 3 payments totaling 1,05,000
        val manojTrips = r.bhadaEntries.filter { it.partyName == "मनोज" }
        assertEquals(3, manojTrips.size)
        assertEquals(107334.0, manojTrips.sumOf { it.amount }, 1.0)
        assertEquals(2, manojTrips.count { it.materialType == "20 + 10 mm" })
        assertEquals(105000.0, r.paymentsReceived.filter { it.partyName == "मनोज" }.sumOf { it.amount }, 1.0)

        // Verify महिपाल has 2 trips totaling 68,134 and 2 payments totaling 55,000
        val mahipalTrips = r.bhadaEntries.filter { it.partyName == "महिपाल" }
        assertEquals(2, mahipalTrips.size)
        assertEquals(68134.0, mahipalTrips.sumOf { it.amount }, 1.0)
        assertEquals(55000.0, r.paymentsReceived.filter { it.partyName == "महिपाल" }.sumOf { it.amount }, 1.0)
    }
}
