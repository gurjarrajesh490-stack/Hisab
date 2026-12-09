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

    @Test
    fun parses5ColumnRakeshPdfByXYColumnBoxesEvenWithGarbledRupeeAndDroppedTimes() {
        // Simulate real ML Kit Text.Element bounding boxes on a 2400px-wide rendered A4 PDF
        // Column X ranges: Date [120..380], Material [420..760], WtRate [800..1240], Amount [1300..1540], Payment [1600..2260]
        val boxes = mutableListOf<OcrWordBox>()
        fun addRow(y: Int, cells: List<Pair<Int, String>>) {
            cells.forEach { (startX, text) ->
                var curX = startX
                text.split(" ").filter { it.isNotBlank() }.forEach { word ->
                    val w = (word.length * 16).coerceAtLeast(24)
                    boxes += OcrWordBox(word, curX, y, curX + w, y + 32)
                    curX += w + 12
                }
            }
        }

        // Title & Header
        addRow(100, listOf(120 to "खाता विवरण — राकेश"))
        addRow(160, listOf(120 to "माल आपूर्ति एवं जमा राशि (PhonePe व Cash) का विवरण"))
        addRow(
            240,
            listOf(
                120 to "दिनांक",
                420 to "माल का विवरण",
                800 to "वजन × भाव",
                1300 to "कुल राशि (₹)",
                1600 to "जमा विवरण (माध्यम एवं राशि)"
            )
        )

        // 12 Trips + 17 Payments — intentionally introduce realistic ML Kit artifacts:
        // "र" / "7" instead of "₹", missing "×" between weight & rate, etc.
        addRow(310, listOf(120 to "4-11-2026", 420 to "सफेद डस्ट", 800 to "44.710 700", 1360 to "31,297", 1600 to "PhonePe", 2060 to "र 14,000"))
        addRow(360, listOf(1600 to "Cash (नकद)", 2060 to "₹ 16,500"))

        addRow(420, listOf(120 to "11-11-26", 420 to "20 mm", 800 to "46.640 × 780", 1360 to "36,379", 1600 to "Cash (नकद)", 2060 to "₹ 37,000"))
        addRow(480, listOf(420 to "निला डस्ट", 800 to "53.790 x 500", 1360 to "26,895", 1600 to "Cash (नकद)", 2060 to "7 21,700"))
        addRow(530, listOf(1600 to "PhonePe", 2060 to "₹ 5,000"))

        addRow(590, listOf(120 to "12-11-26", 420 to "सफेद डस्ट", 800 to "46.330 × 700", 1360 to "32,431", 1600 to "Cash (नकद)", 2060 to "₹ 20,000"))
        addRow(650, listOf(420 to "20 mm", 800 to "50.840 780", 1360 to "39,655", 1600 to "Cash (नकद)", 2060 to "₹ 20,000"))

        addRow(710, listOf(120 to "18-11-26", 420 to "निला डस्ट", 800 to "52.470 × 500", 1360 to "26,235", 1600 to "Cash (नकद)", 2060 to "₹ 20,000"))
        addRow(760, listOf(1600 to "PhonePe", 2060 to "र 10,000"))

        addRow(820, listOf(120 to "21-11-26", 420 to "20 mm", 800 to "47.560 × 780", 1360 to "37,096", 1600 to "Cash (नकद)", 2060 to "₹ 18,000"))
        addRow(870, listOf(1600 to "PhonePe", 2060 to "₹ 18,000"))

        addRow(930, listOf(120 to "25-11-26", 420 to "सफेद डस्ट", 800 to "51.530 × 700", 1360 to "36,071", 1600 to "Cash (नकद)", 2060 to "₹ 25,000"))

        addRow(990, listOf(120 to "30-11-26", 420 to "निला डस्ट", 800 to "53.940 × 500", 1360 to "26,970", 1600 to "Cash (नकद)", 2060 to "₹ 40,000"))
        addRow(1050, listOf(420 to "20 mm", 800 to "52.840 × 780", 1360 to "41,215", 1600 to "PhonePe", 2060 to "₹ 15,000"))

        addRow(1110, listOf(120 to "2-12-26", 420 to "निला डस्ट", 800 to "54.380 × 500", 1360 to "27,190", 1600 to "PhonePe", 2060 to "₹ 30,000"))
        addRow(1160, listOf(1600 to "Cash (नकद)", 2060 to "₹ 20,000"))

        // Mid-table subtotal row (must be skipped!)
        addRow(1220, listOf(120 to "कुल योग (2-12-26 तक)", 1320 to "₹ 3,61,434", 1600 to "कुल जमा:", 2040 to "₹ 3,30,200"))
        addRow(1265, listOf(1600 to "बकाया राशि (Balance):", 2040 to "₹ 31,234"))

        // Final trip after subtotal!
        addRow(1330, listOf(120 to "3-12-26", 420 to "सफेद डस्ट", 800 to "50.070 × 700 (नीचे 750", 1360 to "35,049", 1600 to "PhonePe", 2060 to "₹ 30,000"))
        addRow(1370, listOf(800 to "अंकित)"))

        // Bottom summary box (must be skipped!)
        addRow(1460, listOf(120 to "कुल माल राशि (3-12-26 सहित)", 600 to "₹ 3,96,483", 900 to "कुल जमा (PhonePe: ₹ 1,22,000 + Cash: ₹ 2,38,200)", 1700 to "₹ 3,60,200", 2000 to "शेष बकाया ₹ 36,283"))

        val result = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = DefaultExpenseItems.INITIAL
        )

        org.junit.Assert.assertNotNull(result)
        val parsed = result!!
        assertEquals("राकेश", parsed.detectedPartyName)
        assertEquals(12, parsed.bhadaEntries.size)
        assertEquals(396483.0, parsed.totalBilledAmount, 0.5)
        assertEquals(17, parsed.paymentsReceived.size)
        assertEquals(360200.0, parsed.totalReceivedAmount, 0.5)
        assertEquals(36283.0, parsed.totalBilledAmount - parsed.totalReceivedAmount, 0.5)

        // Verify chronological order from 2026-11-04 to 2026-12-03
        assertEquals("2026-11-04", parsed.bhadaEntries.first().dateIso)
        assertEquals("2026-12-03", parsed.bhadaEntries.last().dateIso)
        assertEquals(44.710, parsed.bhadaEntries.first().weightTons, 0.001)
        assertEquals(700.0, parsed.bhadaEntries.first().ratePerTon, 0.01)
    }

    @Test
    fun parses7ColumnPdfWithLoadingAndUnloadingLocations() {
        // Matches user's exact 7-column Navy header screenshot (including 2-line wrapped headers!)
        val boxes = mutableListOf<OcrWordBox>()
        fun addRow(y: Int, cells: List<Pair<Int, String>>) {
            cells.forEach { (startX, text) ->
                var curX = startX
                text.split(" ").filter { it.isNotBlank() }.forEach { word ->
                    val w = (word.length * 14).coerceAtLeast(22)
                    boxes += OcrWordBox(word, curX, y, curX + w, y + 28)
                    curX += w + 10
                }
            }
        }

        addRow(90, listOf(100 to "खाता विवरण — राकेश"))
        // 2-line wrapped Navy header
        addRow(
            200,
            listOf(
                100 to "दिनांक",
                320 to "माल का",
                600 to "लोडिंग",
                880 to "अनलोडिंग",
                1160 to "वजन × भाव",
                1480 to "कुल राशि",
                1720 to "जमा विवरण (माध्यम एवं राशि)"
            )
        )
        addRow(
            234,
            listOf(
                320 to "विवरण",
                600 to "स्थान",
                880 to "स्थान",
                1520 to "(₹)"
            )
        )

        // Data rows in 7 columns
        addRow(
            310,
            listOf(
                100 to "4-11-2026",
                320 to "सफेद डस्ट",
                600 to "नीमराणा क्रेशर",
                880 to "बहरोड़ साइट",
                1160 to "44.710 × 700",
                1520 to "31,297",
                1720 to "PhonePe",
                2100 to "₹ 14,000"
            )
        )
        addRow(356, listOf(1720 to "Cash (नकद)", 2100 to "₹ 16,500"))
        addRow(
            420,
            listOf(
                100 to "11-11-26",
                320 to "20 mm",
                600 to "कोटपूतली",
                880 to "शाहपुरा प्लांट",
                1160 to "46.640 × 780",
                1520 to "36,379",
                1720 to "Cash (नकद)",
                2100 to "₹ 37,000"
            )
        )

        val result = OnDeviceLedgerOcrParser.parseTableFromWordBoxes(
            pages = listOf(boxes),
            typedText = "",
            expenseItems = DefaultExpenseItems.INITIAL
        )

        org.junit.Assert.assertNotNull(result)
        val parsed = result!!
        assertEquals("राकेश", parsed.detectedPartyName)
        assertEquals(2, parsed.bhadaEntries.size)

        val t1 = parsed.bhadaEntries[0]
        assertEquals("2026-11-04", t1.dateIso)
        assertEquals(MaterialTypes.SAFED_DUST, t1.materialType)
        assertEquals("नीमराणा क्रेशर", t1.loadingLocation)
        assertEquals("बहरोड़ साइट", t1.unloadingLocation)
        assertEquals(44.710, t1.weightTons, 0.001)
        assertEquals(700.0, t1.ratePerTon, 0.01)
        assertEquals(31297.0, t1.amount, 0.5)

        val t2 = parsed.bhadaEntries[1]
        assertEquals("2026-11-11", t2.dateIso)
        assertEquals(MaterialTypes.MM_20, t2.materialType)
        assertEquals("कोटपूतली", t2.loadingLocation)
        assertEquals("शाहपुरा प्लांट", t2.unloadingLocation)
        assertEquals(36379.0, t2.amount, 0.5)

        assertEquals(3, parsed.paymentsReceived.size)
        assertEquals(67500.0, parsed.totalReceivedAmount, 0.5)
    }

    @Test
    fun routeLocationCodecRoundTripsLoadingAndUnloading() {
        val encoded = com.example.util.RouteLocationCodec.encode("नीमराणा क्रेशर", "बहरोड़ साइट", "चालान 12")
        val decoded = com.example.util.RouteLocationCodec.decode("[पुराना हिसाब] $encoded")
        assertEquals("नीमराणा क्रेशर", decoded.loadingLocation)
        assertEquals("बहरोड़ साइट", decoded.unloadingLocation)
        assertEquals("चालान 12", decoded.extraNote)
    }
}
