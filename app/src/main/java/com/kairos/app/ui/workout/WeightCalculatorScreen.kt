package com.kairos.app.ui.workout
import com.kairos.app.ui.nav.KairosIcons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

// Bar proportions taken from the uploaded Claude Design SVGs (viewBox 304x80):
// shaft half-width 49, collars 11 wide, sleeves 89 long / 22 tall, collars 30
// tall, straight shaft 8 tall, EZ dip 12; flat corners, no end caps, a light
// outline. Plates keep real mm sizes (SCALE) and the sleeve extends to hold them.
private const val SCALE = 0.42f
private const val SHAFT_HALF = 49f
private const val COLLAR = 11f
private const val END = 14f
private const val SLEEVE_MIN = 89f
private const val AXIS = 150f
private const val VIEW_H = 300f
private const val SLEEVE_H = 22f
private const val COLLAR_H = 30f
private const val SHAFT_H = 8f
private const val EZ_AMP = 12f
private const val SLEEVE_R = 2f // rounded outer corners only
private const val COLLAR_R = 1.5f
private const val SHAFT_R = 1f

private val SLEEVE = Color(0xFFB7BDC4)
private val COLLAR_C = Color(0xFF7C848D)
private val SHAFT = Color(0xFF9AA1A9)
private val OUTLINE = Color(0x596F767E) // #6f767e @ 0.35

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeightCalculatorScreen(
    onBack: () -> Unit,
    onUseWeight: ((String) -> Unit)? = null,
    useLabel: String = "",
    /** A set's weight to load (v0.427); switching the bar reloads it. 0 = empty bar. */
    startTotal: Double = 0.0,
    /** The bar's type to start on (v0.515): "ez" for an EZ bar movement. */
    startBar: String = "",
) {
    val firstBar = BARS.firstOrNull { startBar.isNotBlank() && it.type == startBar } ?: BARS[0]
    var bar by remember { mutableStateOf(firstBar) }
    var loaded by remember {
        mutableStateOf(if (startTotal > 0) platesFor(startTotal, firstBar.weight) else listOf<String>())
    } // plate ids, one entry = one pair
    // The household's bars and plates (0.636, server 0.867); none entered: any plate.
    var bars by remember { mutableStateOf(BARS) }
    var owned by remember { mutableStateOf<List<OwnedPlate>?>(null) }
    val session = com.kairos.app.ui.common.rememberContainer().sessionRepository
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val stock = runCatching { session.calculatorStock() }.getOrNull() ?: return@LaunchedEffect
        val short = { b: com.kairos.app.data.remote.dto.BarStockDto -> if (b.ez) "EZ" else fmtWeight(b.weight) }
        val mine = stock.bars.map { b ->
            BarOption(
                weight = b.weight,
                label = if (stock.bars.count { short(it) == short(b) } > 1) b.label else short(b),
                type = if (b.ez) "ez" else "straight",
            )
        }
        val own = ownedPlates(stock = stock.plates)
        val first = mine.firstOrNull { startBar.isNotBlank() && it.type == startBar } ?: mine.firstOrNull() ?: firstBar
        if (mine.isNotEmpty()) bars = mine
        owned = own
        bar = first
        if (startTotal > 0) loaded = platesForStock(total = startTotal, barWeight = first.weight, owned = own)
    }
    fun left(id: String): Int =
        owned?.let { o -> (o.firstOrNull { it.id == id }?.pairs ?: 0) - loaded.count { it == id } } ?: Int.MAX_VALUE

    val total = bar.weight + loaded.sumOf { (PLATE_BY_ID[it]?.weight ?: 0.0) * 2 }
    val perSide = loaded.mapNotNull { PLATE_BY_ID[it] }
        .sortedWith(compareByDescending<Plate> { it.diameterMm }.thenByDescending { it.weight })
    val counts = loaded.groupingBy { it }.eachCount()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Weight calculator") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(KairosIcons.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { inner ->
        Column(
            Modifier
                .padding(inner)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp),
            ) {
                Barbell(perSide, bar.type)
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${fmtWeight(total)} lb",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (onUseWeight != null) {
                    Button(onClick = { onUseWeight(fmtWeight(total)) }) {
                        Text(useLabel.ifBlank { "Use this weight" })
                    }
                }
            }

            // Bar selector + Clear
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Bar", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(Modifier.padding(start = 8.dp).weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    bars.forEach { b ->
                        val on = b.label == bar.label
                        Text(
                            b.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    1.dp,
                                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(16.dp),
                                )
                                .clickable {
                                    bar = b
                                    if (startTotal > 0) loaded = platesForStock(total = startTotal, barWeight = b.weight, owned = owned)
                                }
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                TextButton(onClick = { loaded = emptyList() }, enabled = loaded.isNotEmpty()) {
                    Text("Clear")
                }
            }

            // Loaded (tap to remove a pair)
            if (loaded.isNotEmpty()) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    counts.forEach { (id, n) ->
                        val p = PLATE_BY_ID[id] ?: return@forEach
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(p.color)
                                .clickable { loaded = removeLast(loaded, id) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${fmtWeight(p.weight)} ×$n  ✕",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (p.darkLabel) Color(0xFF1F1F22) else Color.White,
                            )
                        }
                    }
                }
            }

            // Plate pickers
            // The plates on hand only (0.636), fractional left out; none entered: all.
            val own = owned
            if (own != null) {
                PlateRow("Your plates", own.mapNotNull { PLATE_BY_ID[it.id] }.filter { left(it.id) > 0 }) { loaded = loaded + it }
            } else {
                PlateRow("Bumpers", BUMPERS) { loaded = loaded + it }
                PlateRow("Steel", STEEL) { loaded = loaded + it }
                PlateRow("Fractional", FRACTIONS) { loaded = loaded + it }
            }
        }
    }
}

private fun removeLast(list: List<String>, id: String): List<String> {
    val i = list.lastIndexOf(id)
    if (i == -1) return list
    return list.toMutableList().also { it.removeAt(i) }
}

@Composable
private fun PlateRow(title: String, plates: List<Plate>, onAdd: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            plates.forEach { p ->
                Box(
                    Modifier
                        .size(width = 52.dp, height = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(p.color)
                        .border(2.dp, Color(0x33000000), RoundedCornerShape(12.dp))
                        .clickable { onAdd(p.id) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        fmtWeight(p.weight),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (p.darkLabel) Color(0xFF1F1F22) else Color.White,
                    )
                }
            }
        }
    }
}

/** The loaded barbell — bar (straight or EZ) with plates stepping out from each
 *  collar, mirrored. Ported from the web Barbell (weight-calculator.tsx). */
@Composable
private fun Barbell(perSide: List<Plate>, barType: String) {
    val measurer = rememberTextMeasurer()
    val sideThickness = perSide.sumOf { (it.thicknessMm * SCALE).toDouble() }.toFloat()
    val sleeveLen = maxOf(SLEEVE_MIN, sideThickness + END)
    val half = SHAFT_HALF + COLLAR + sleeveLen
    val width = half * 2f
    val cx = width / 2f

    Canvas(Modifier.fillMaxWidth().aspectRatio(width / VIEW_H)) {
        val k = size.width / width
        fun sx(v: Float) = v * k
        fun sy(v: Float) = v * k
        // Fill + your light outline, with a small uniform corner radius.
        fun barRect(x: Float, y: Float, w: Float, h: Float, c: Color, radius: Float) {
            val rr = minOf(radius, w / 2f, h / 2f)
            val cr = CornerRadius(rr * k, rr * k)
            drawRoundRect(color = c, topLeft = Offset(sx(x), sy(y)), size = Size(w * k, h * k), cornerRadius = cr)
            drawRoundRect(color = OUTLINE, topLeft = Offset(sx(x), sy(y)), size = Size(w * k, h * k), cornerRadius = cr, style = Stroke(width = 1f))
        }
        fun rrect(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) {
            drawRoundRect(
                color = c,
                topLeft = Offset(sx(x), sy(y)),
                size = Size(w * k, h * k),
                cornerRadius = CornerRadius(r * k, r * k),
            )
        }
        // A sleeve: the OUTER end (far from centre) has rounded corners; the
        // inner end (toward the collar) stays square. Matches the uploaded art.
        fun sleeve(innerX: Float, outerX: Float, r: Float) {
            val top = AXIS - SLEEVE_H / 2
            val bot = AXIS + SLEEVE_H / 2
            val dir = if (outerX > innerX) 1f else -1f
            val p = Path()
            p.moveTo(sx(innerX), sy(top))
            p.lineTo(sx(outerX - dir * r), sy(top))
            p.quadraticBezierTo(sx(outerX), sy(top), sx(outerX), sy(top + r))
            p.lineTo(sx(outerX), sy(bot - r))
            p.quadraticBezierTo(sx(outerX), sy(bot), sx(outerX - dir * r), sy(bot))
            p.lineTo(sx(innerX), sy(bot))
            p.close()
            drawPath(p, SLEEVE)
            drawPath(p, OUTLINE, style = Stroke(width = 1f))
        }

        // sleeves (outer corners rounded, r=2)
        val rInner = cx + SHAFT_HALF + COLLAR
        sleeve(rInner, rInner + sleeveLen, SLEEVE_R)
        val lInner = cx - SHAFT_HALF - COLLAR
        sleeve(lInner, lInner - sleeveLen, SLEEVE_R)
        // collars (rx 1.5)
        barRect(cx + SHAFT_HALF, AXIS - COLLAR_H / 2, COLLAR, COLLAR_H, COLLAR_C, COLLAR_R)
        barRect(cx - SHAFT_HALF - COLLAR, AXIS - COLLAR_H / 2, COLLAR, COLLAR_H, COLLAR_C, COLLAR_R)

        // shaft — straight (rx 1), or your EZ W-path (round joins, butt ends)
        if (barType == "ez") {
            val path = ezPath(cx, k)
            drawPath(path, OUTLINE, style = Stroke(width = 10f * k, cap = androidx.compose.ui.graphics.StrokeCap.Butt, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            drawPath(path, SHAFT, style = Stroke(width = 8f * k, cap = androidx.compose.ui.graphics.StrokeCap.Butt, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        } else {
            barRect(cx - SHAFT_HALF, AXIS - SHAFT_H / 2, 2 * SHAFT_HALF, SHAFT_H, SHAFT, SHAFT_R)
        }

        // plates — laid from each collar outward, mirrored.
        var x = cx + SHAFT_HALF + COLLAR
        for (p in perSide) {
            val w = p.thicknessMm * SCALE
            val h = p.diameterMm * SCALE
            val r = min(3f, w / 2f)
            // right
            rrect(x, AXIS - h / 2f, w, h, r, p.color)
            drawRoundRectStroke(x, AXIS - h / 2f, w, h, r, k)
            // left (mirror)
            val lx = width - x - w
            rrect(lx, AXIS - h / 2f, w, h, r, p.color)
            drawRoundRectStroke(lx, AXIS - h / 2f, w, h, r, k)
            // label (rotated) when the plate is wide enough
            if (w * k > 15f) {
                drawPlateLabel(measurer, fmtWeight(p.weight), sx(x + w / 2f), sy(AXIS), p.darkLabel)
                drawPlateLabel(measurer, fmtWeight(p.weight), sx(lx + w / 2f), sy(AXIS), p.darkLabel)
            }
            x += w + 1.5f
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectStroke(
    x: Float, y: Float, w: Float, h: Float, r: Float, k: Float,
) {
    drawRoundRect(
        color = Color(0x59000000),
        topLeft = Offset(x * k, y * k),
        size = Size(w * k, h * k),
        cornerRadius = CornerRadius(r * k, r * k),
        style = Stroke(width = 1f),
    )
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawPlateLabel(
    measurer: androidx.compose.ui.text.TextMeasurer,
    text: String,
    cxPx: Float,
    cyPx: Float,
    dark: Boolean,
) {
    val result = measurer.measure(text, TextStyle(fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
    rotate(90f, pivot = Offset(cxPx, cyPx)) {
        drawText(
            result,
            color = if (dark) Color(0xFF1F1F22) else Color.White,
            topLeft = Offset(cxPx - result.size.width / 2f, cyPx - result.size.height / 2f),
        )
    }
}

/** The EZ-curl W shaft, matching the uploaded SVG exactly:
 *  flat from each collar to ±31, dips down 12 at ±18, peak at centre. */
private fun ezPath(cx: Float, k: Float): Path {
    fun x(off: Float) = (cx + off) * k
    val top = AXIS * k
    val dip = (AXIS + EZ_AMP) * k
    val p = Path()
    p.moveTo(x(-SHAFT_HALF), top)   // cx-49
    p.lineTo(x(-31f), top)
    p.lineTo(x(-18f), dip)
    p.lineTo(x(0f), top)
    p.lineTo(x(18f), dip)
    p.lineTo(x(31f), top)
    p.lineTo(x(SHAFT_HALF), top)    // cx+49
    return p
}
