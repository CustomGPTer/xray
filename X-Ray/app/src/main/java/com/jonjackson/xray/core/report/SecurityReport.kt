// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.report

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.jonjackson.xray.core.perm.Risk
import com.jonjackson.xray.core.scan.SdkScan
import com.jonjackson.xray.core.xray.ComponentType
import com.jonjackson.xray.core.xray.PrivacyScore
import com.jonjackson.xray.core.xray.XrayReport
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A block of the report. Kept separate from drawing so the content can be checked on its own. */
sealed interface Block {
    data class Heading(val text: String) : Block
    data class Para(val text: String, val muted: Boolean = false) : Block
    data class Facts(val rows: List<Pair<String, String>>) : Block
    data class Items(val rows: List<Item>) : Block
}

/** One line in a list, with a coloured marker for how serious it is. */
data class Item(val title: String, val detail: String, val level: Level)
enum class Level(val label: String) { HIGH("High"), MEDIUM("Medium"), LOW("Low"), OK("OK"), INFO("Info") }

data class ReportDoc(val title: String, val subtitle: String, val score: Int?, val grade: String?, val generated: String, val blocks: List<Block>)

object SecurityReport {
    private fun lv(r: Risk) = when (r) { Risk.HIGH -> Level.HIGH; Risk.MEDIUM -> Level.MEDIUM; Risk.LOW -> Level.LOW; Risk.NONE -> Level.OK }
    private val day = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale.UK)
    private fun date(t: Long) = if (t <= 0) "—" else SimpleDateFormat("d MMM yyyy", Locale.UK).format(Date(t))

    fun build(r: XrayReport, scan: SdkScan?, now: Long = System.currentTimeMillis()): ReportDoc {
        val e = r.entry
        val score = PrivacyScore.compute(r, scan)
        // Without a finished code check there is no final score: the report says so and leaves it out.
        val final = scan != null && scan.complete
        val blocks = ArrayList<Block>()

        blocks += Block.Heading("Summary")
        val high = r.perms.count { it.desc.risk == Risk.HIGH }
        val failed = r.flags.filter { !it.passed }
        if (!final) blocks += Block.Items(listOf(Item("Preliminary report", if (scan == null) "The app's code hadn't been checked for advertising and tracking kits, so there is no privacy score." else "The code check didn't finish (${scan.problem}), so there is no privacy score and kits in the unread code wouldn't be listed.", Level.MEDIUM)))
        blocks += Block.Para(buildString {
            if (final) append("${e.label} scores ${score.score} out of 100 (${score.grade.lowercase()}). ")
            append("It asks for ${r.perms.size} permission${if (r.perms.size == 1) "" else "s"}, $high of them high risk")
            if (final) append(", and contains ${scan!!.ads.size} advertising kit${if (scan.ads.size == 1) "" else "s"} and ${scan.trackers.size} tracker${if (scan.trackers.size == 1) "" else "s"}")
            append(". ")
            append(if (failed.isEmpty()) "It passed every security check." else "${failed.size} security check${if (failed.size == 1) "" else "s"} need attention.")
        })
        if (final && score.lines.isNotEmpty()) blocks += Block.Items(score.lines.map { (t, pts) -> Item(t, "$pts points", if (pts <= -10) Level.HIGH else if (pts <= -5) Level.MEDIUM else Level.LOW) })

        blocks += Block.Heading("The app")
        blocks += Block.Facts(listOfNotNull(
            "Name" to e.label, "Package" to e.packageName, "Version" to "${e.versionName} (${e.versionCode})",
            "Android" to "Needs API ${e.minSdk} or later, built for API ${e.targetSdk}",
            "Size" to human(e.sizeBytes) + if (e.isSplit) " in ${e.splitCount + 1} parts" else "",
            "Source" to (if (r.isArchive) "APK file" else r.installer?.let { "Installed by $it" } ?: "Installed"),
            ("Installed" to date(e.firstInstall)).takeIf { !r.isArchive },
            ("Last updated" to date(e.lastUpdate)).takeIf { !r.isArchive },
            "Code" to "${r.dexCount} dex file${if (r.dexCount == 1) "" else "s"}" + (scan?.let { ", ${"%,d".format(it.classCount)} classes" } ?: ""),
        ))

        blocks += Block.Heading("Security checks")
        blocks += Block.Items(r.flags.map { Item(it.title, it.detail, if (it.passed) Level.OK else lv(it.severity)) })

        blocks += Block.Heading("Permissions (${r.perms.size})")
        if (r.perms.isEmpty()) blocks += Block.Para("This app asks for no permissions.", muted = true)
        else blocks += Block.Items(r.perms.sortedByDescending { it.desc.risk.rank }.map { p ->
            Item(p.desc.title, "${p.desc.plain}  ${p.name.removePrefix("android.permission.")}" + when (p.granted) { true -> " · granted"; false -> " · not granted"; null -> "" }, lv(p.desc.risk))
        })

        blocks += Block.Heading("Advertising and tracking")
        when {
            scan == null -> blocks += Block.Para("The app's code wasn't scanned.", muted = true)
            !scan.complete && scan.hits.isEmpty() -> blocks += Block.Para("The code check didn't finish (${scan.problem}), so this can't say whether kits are present.", muted = true)
            scan.hits.isEmpty() -> blocks += Block.Para("None of the ${com.jonjackson.xray.core.scan.SdkSignatures.all.size} advertising and tracking kits X-Ray knows about were found.")
            else -> blocks += Block.Items(scan.hits.map { h ->
                Item("${h.sdk.name} (${h.sdk.kind.label.lowercase()})", "${h.sdk.about} ${h.classes} class${if (h.classes == 1) "" else "es"} found.", if (h.sdk.kind.name == "ADS") Level.HIGH else Level.MEDIUM)
            })
        }

        val open = r.components.filter { it.openToOtherApps && it.type != ComponentType.ACTIVITY }
        val off = r.components.count { !it.enabled }
        blocks += Block.Heading("Parts other apps can start")
        blocks += Block.Para("${r.components.size} components: " + ComponentType.entries.joinToString(", ") { t -> "${r.components.count { it.type == t }} ${t.label.lowercase()}" } + "." +
            if (off > 0) " $off of them switched off, which don't count." else "")
        // Every open part is listed; the PDF runs onto as many pages as it needs.
        if (open.isEmpty()) blocks += Block.Para("No active background parts are open to every app without a permission.", muted = true)
        else blocks += Block.Items(open.map { Item(it.name.substringAfterLast('.'), "${it.type.label.removeSuffix("s")}${if (it.type == ComponentType.PROVIDER) " (${it.access})" else ""} · ${it.name}", Level.LOW) })

        blocks += Block.Heading("Signature")
        if (r.certs.isEmpty()) blocks += Block.Para("No signing certificate found.", muted = true)
        r.certs.forEachIndexed { i, c ->
            blocks += Block.Facts(listOf(
                "Certificate" to "${i + 1} of ${r.certs.size}" + if (r.certRotated) " (key rotated)" else "",
                "Subject" to c.subject, "Issuer" to if (c.selfSigned) "Self-signed" else c.issuer,
                "Valid" to "${date(c.notBefore)} to ${date(c.notAfter)}", "Algorithm" to "${c.sigAlg}, ${c.keyAlg} ${c.keyBits}-bit",
                "SHA-256" to c.sha256,
            ))
        }

        if (r.nativeLibs.isNotEmpty()) {
            blocks += Block.Heading("Native code")
            blocks += Block.Para(r.nativeLibs.groupBy { it.abi }.entries.joinToString("; ") { (abi, l) -> "$abi: ${l.size} librar${if (l.size == 1) "y" else "ies"}" } + ".")
        }

        blocks += Block.Heading("About this report")
        blocks += Block.Para("Made on this phone by X-Ray from the app's own files. Nothing about the app was uploaded. " +
            "The score is a quick guide, not a verdict: an app can need a high-risk permission for a good reason. " +
            "Advertising and tracking kits are found by matching known code names; a kit whose names were scrambled may not be found.", muted = true)

        return ReportDoc(if (final) "Security report" else "Preliminary security report", "${e.label} ${e.versionName}", if (final) score.score else null, if (final) score.grade else null, day.format(Date(now)), blocks)
    }

    /** Shortens [text] with an ellipsis so it fits [width] in paint [p]. */
    internal fun fit(text: String, p: Paint, width: Float): String =
        if (p.measureText(text) <= width) text else android.text.TextUtils.ellipsize(text, TextPaint(p), width, android.text.TextUtils.TruncateAt.END).toString()

    fun human(b: Long): String = when {
        b >= 1L shl 30 -> "%.2f GB".format(b / 1073741824.0)
        b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
        b >= 1024 -> "%.0f KB".format(b / 1024.0)
        else -> "$b bytes"
    }

    // ============================ PDF ============================

    private const val W = 595; private const val H = 842; private const val M = 44f

    /** Draws [doc] as an A4 PDF. [icon] is the app's icon, if there is one. */
    fun writePdf(doc: ReportDoc, icon: Bitmap?, out: OutputStream) {
        val pdf = PdfDocument()
        var pageNo = 0
        lateinit var page: PdfDocument.Page
        lateinit var c: Canvas
        var y = 0f
        val ink = Color.rgb(16, 22, 38); val muted = Color.rgb(98, 108, 130); val accent = Color.rgb(13, 148, 136); val line = Color.rgb(226, 230, 238)
        fun tp(size: Float, color: Int, bold: Boolean = false, mono: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color
            typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        fun layout(text: String, p: TextPaint, width: Float) = StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(1.5f, 1f).build()

        fun footer() {
            val p = tp(8f, muted)
            c.drawLine(M, H - 34f, W - M, H - 34f, Paint().apply { color = line; strokeWidth = 0.8f })
            val n = "Page $pageNo"; val nw = p.measureText(n)
            c.drawText(fit("${doc.subtitle} · ${doc.title} · ${doc.generated}", p, W - 2 * M - nw - 12f), M, H - 22f, p)
            c.drawText(n, W - M - nw, H - 22f, p)
        }
        fun newPage() {
            if (pageNo > 0) { footer(); pdf.finishPage(page) }
            pageNo++
            page = pdf.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            c = page.canvas
            y = M
            if (pageNo > 1) {
                val hp = tp(9f, muted, bold = true); c.drawText(fit(doc.subtitle, hp, W - 2 * M), M, y + 8f, hp); y += 22f
            }
        }
        fun ensure(h: Float) { if (y + h > H - 50f) newPage() }

        newPage()
        // Cover band
        c.drawRoundRect(RectF(M, y, W - M, y + 112f), 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(10, 16, 32) })
        icon?.let { c.drawBitmap(it, null, RectF(M + 18f, y + 22f, M + 86f, y + 90f), Paint(Paint.FILTER_BITMAP_FLAG)) }
        val tx = M + if (icon != null) 102f else 20f
        // The heading is measured against the room left before the score ring, and shortened if needed.
        val room = (if (doc.score != null) W - M - 58f - 34f - 16f else W - M - 20f) - tx
        c.drawText(fit(doc.title.uppercase(), tp(9f, Color.rgb(46, 230, 197), bold = true).apply { letterSpacing = 0.15f }, room), tx, y + 36f, tp(9f, Color.rgb(46, 230, 197), bold = true).apply { letterSpacing = 0.15f })
        val big = tp(20f, Color.WHITE, bold = true)
        if (big.measureText(doc.subtitle) > room) big.textSize = maxOf(14f, 20f * room / big.measureText(doc.subtitle))
        c.drawText(fit(doc.subtitle, big, room), tx, y + 62f, big)
        c.drawText(fit(doc.generated, tp(9f, Color.rgb(170, 180, 205)), room), tx, y + 82f, tp(9f, Color.rgb(170, 180, 205)))
        doc.score?.let { s ->
            val cx = W - M - 58f; val cy = y + 56f
            val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 7f; strokeCap = Paint.Cap.ROUND }
            ring.color = Color.argb(60, 255, 255, 255); c.drawCircle(cx, cy, 34f, ring)
            ring.color = when { s >= 90 -> Color.rgb(52, 211, 153); s >= 70 -> Color.rgb(46, 230, 197); s >= 50 -> Color.rgb(255, 181, 71); else -> Color.rgb(255, 93, 115) }
            c.drawArc(RectF(cx - 34f, cy - 34f, cx + 34f, cy + 34f), -90f, 360f * s / 100f, false, ring)
            val sp = tp(20f, Color.WHITE, bold = true); val st = "$s"; c.drawText(st, cx - sp.measureText(st) / 2, cy + 7f, sp)
            val gp = tp(8f, Color.rgb(170, 180, 205)); val g = doc.grade ?: ""; c.drawText(g, cx - gp.measureText(g) / 2, cy + 52f, gp)
        }
        y += 132f

        val body = tp(10f, ink); val small = tp(8.6f, muted)
        val dot = Paint(Paint.ANTI_ALIAS_FLAG)
        fun levelColour(l: Level) = when (l) {
            Level.HIGH -> Color.rgb(225, 29, 72); Level.MEDIUM -> Color.rgb(217, 119, 6); Level.LOW -> Color.rgb(37, 99, 235)
            Level.OK -> Color.rgb(5, 150, 105); Level.INFO -> muted
        }
        for (b in doc.blocks) when (b) {
            is Block.Heading -> {
                ensure(48f); y += 10f
                c.drawText(b.text, M, y + 14f, tp(14f, ink, bold = true))
                c.drawRect(M, y + 20f, M + 28f, y + 22.5f, Paint().apply { color = accent })
                y += 32f
            }
            is Block.Para -> {
                val l = layout(b.text, if (b.muted) small else body, W - 2 * M)
                ensure(l.height + 8f)
                c.save(); c.translate(M, y); l.draw(c); c.restore(); y += l.height + 10f
            }
            is Block.Facts -> {
                for ((k, v) in b.rows) {
                    val mono = k == "SHA-256" || k == "Package"
                    val l = layout(v, if (mono) tp(8.6f, ink, mono = true) else body, W - 2 * M - 120f)
                    ensure(l.height + 8f)
                    c.drawText(k, M, y + 10f, small)
                    c.save(); c.translate(M + 120f, y); l.draw(c); c.restore()
                    y += l.height + 7f
                }
                y += 6f
            }
            is Block.Items -> for (it in b.rows) {
                val tl = layout(it.title, tp(10f, ink, bold = true), W - 2 * M - 90f)
                val dl = layout(it.detail, small, W - 2 * M - 90f)
                val h = tl.height + dl.height + 12f
                ensure(h)
                val col = levelColour(it.level)
                val pill = tp(7.5f, col, bold = true); val pw = pill.measureText(it.level.label.uppercase()) + 14f
                c.drawRoundRect(RectF(M, y + 1f, M + pw, y + 14f), 7f, 7f, dot.apply { color = col; alpha = 30 })
                c.drawText(it.level.label.uppercase(), M + 7f, y + 10.5f, pill)
                c.save(); c.translate(M + 80f, y); tl.draw(c); c.translate(0f, tl.height + 1f); dl.draw(c); c.restore()
                y += h
                c.drawLine(M + 80f, y - 5f, W - M, y - 5f, Paint().apply { color = line; strokeWidth = 0.5f })
            }
        }
        footer(); pdf.finishPage(page)
        pdf.writeTo(out); pdf.close()
    }
}
