package com.example.desktop.dastyar

import org.w3c.dom.Element
import org.w3c.dom.Node
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile
import javax.xml.parsers.DocumentBuilderFactory

/** One worksheet as rows of cell text (the first row is shown as the header). */
data class Sheet(val name: String, val rows: List<List<String>>)

/**
 * «اکسل ← CSV / HTML تعاملی». Reads .xlsx/.xlsm directly from their XML parts (no Office or
 * POI needed) and .csv files; values are shown as stored (dates appear as Excel serial numbers
 * unless the cell holds text).
 */
object Sheets {
    fun read(file: File): List<Sheet> = when (file.extension.lowercase()) {
        "csv" -> listOf(Sheet(file.nameWithoutExtension, parseCsv(file.readText(Charsets.UTF_8).removePrefix("﻿"))))
        "xlsx", "xlsm" -> readXlsx(file)
        else -> throw IOException("این قالب پشتیبانی نمی‌شود؛ فایل XLSX یا CSV انتخاب کنید")
    }

    private fun xml(zip: ZipFile, path: String): Element? {
        val entry = zip.getEntry(path) ?: return null
        val f = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            // No DTDs or external entities from an untrusted workbook.
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            setFeature("http://xml.org/sax/features/external-general-entities", false)
            setFeature("http://xml.org/sax/features/external-parameter-entities", false)
            isXIncludeAware = false
            isExpandEntityReferences = false
        }
        return zip.getInputStream(entry).use { f.newDocumentBuilder().parse(it).documentElement }
    }

    private fun Element.children(local: String): List<Element> {
        val out = ArrayList<Element>()
        var n: Node? = firstChild
        while (n != null) {
            if (n is Element && (n.localName ?: n.nodeName) == local) out += n
            n = n.nextSibling
        }
        return out
    }

    private fun Element.descendants(local: String): List<Element> {
        val list = getElementsByTagNameNS("*", local)
        return (0 until list.length).map { list.item(it) as Element }
    }

    fun readXlsx(file: File): List<Sheet> = ZipFile(file).use { zip ->
        val shared = xml(zip, "xl/sharedStrings.xml")?.children("si")?.map { si -> si.descendants("t").joinToString("") { it.textContent } } ?: emptyList()
        val rels = xml(zip, "xl/_rels/workbook.xml.rels")?.children("Relationship")?.associate { it.getAttribute("Id") to it.getAttribute("Target") } ?: emptyMap()
        val workbook = xml(zip, "xl/workbook.xml") ?: throw IOException("فایل اکسل معتبر نیست")
        val relNs = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        workbook.descendants("sheet").mapNotNull { s ->
            val target = rels[s.getAttributeNS(relNs, "id")] ?: return@mapNotNull null
            val path = if (target.startsWith("/")) target.removePrefix("/") else "xl/" + target.removePrefix("./")
            val root = xml(zip, path) ?: return@mapNotNull null
            Sheet(s.getAttribute("name"), sheetRows(root, shared))
        }
    }

    private fun sheetRows(root: Element, shared: List<String>): List<List<String>> {
        val rows = sortedMapOf<Int, MutableMap<Int, String>>()
        var nextRow = 1
        for (row in root.descendants("row")) {
            val r = row.getAttribute("r").toIntOrNull() ?: nextRow
            nextRow = r + 1
            val cells = rows.getOrPut(r) { sortedMapOf() }
            var nextCol = 0
            for (c in row.children("c")) {
                val col = columnIndex(c.getAttribute("r")) ?: nextCol
                nextCol = col + 1
                val v = c.children("v").firstOrNull()?.textContent
                cells[col] = when (c.getAttribute("t")) {
                    "s" -> v?.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    "inlineStr" -> c.descendants("t").joinToString("") { it.textContent }
                    "b" -> if (v == "1") "TRUE" else "FALSE"
                    else -> v?.let(::tidyNumber) ?: ""
                }
            }
        }
        if (rows.isEmpty()) return emptyList()
        val width = rows.values.maxOf { (it.keys.maxOrNull() ?: -1) + 1 }
        val first = rows.firstKey()
        return (first..rows.lastKey()).map { r -> val cells = rows[r].orEmpty(); List(width) { cells[it] ?: "" } }
    }

    /** "C12" → 2 (zero-based column). */
    fun columnIndex(ref: String): Int? {
        val letters = ref.takeWhile { it.isLetter() }.uppercase()
        if (letters.isEmpty()) return null
        return letters.fold(0) { acc, ch -> acc * 26 + (ch - 'A' + 1) } - 1
    }

    /** "3.0" → "3"; leaves everything else alone. */
    private fun tidyNumber(v: String): String = if (v.endsWith(".0") && v.dropLast(2).toLongOrNull() != null) v.dropLast(2) else v

    fun toCsv(rows: List<List<String>>): String = rows.joinToString("\r\n") { row ->
        row.joinToString(",") { cell -> if (cell.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + cell.replace("\"", "\"\"") + "\"" else cell }
    }

    fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else quoted = false
                } else cell.append(ch)
            } else when (ch) {
                '"' -> quoted = true
                ',' -> { row += cell.toString(); cell.clear() }
                '\r' -> Unit
                '\n' -> { row += cell.toString(); cell.clear(); rows += row; row = ArrayList() }
                else -> cell.append(ch)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row }
        return rows
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")

    /** A standalone, offline, searchable and sortable HTML page of the workbook. */
    fun interactiveHtml(title: String, sheets: List<Sheet>): String {
        val data = JSONArray(sheets.map { s -> JSONObject().put("name", s.name).put("rows", JSONArray(s.rows.map { JSONArray(it) })) })
        val json = data.toString().replace("<", "\\u003c")
        return HTML_TEMPLATE.replace("%TITLE%", esc(title)).replace("%DATA%", json)
    }

    private val HTML_TEMPLATE = """<!doctype html>
<html lang="fa" dir="auto"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>%TITLE%</title>
<style>
:root{--bg:#f5f7fb;--card:#fff;--ink:#172033;--muted:#667085;--line:#e4e7ec;--acc:#2563eb;--hl:#fff3bf}
@media (prefers-color-scheme:dark){:root{--bg:#0f1420;--card:#171d2b;--ink:#e6e9ef;--muted:#98a2b3;--line:#2a3245;--acc:#60a5fa;--hl:#5c4a00}}
*{box-sizing:border-box}body{margin:0;font-family:Vazirmatn,Tahoma,system-ui,sans-serif;background:var(--bg);color:var(--ink)}
header{position:sticky;top:0;z-index:2;background:var(--card);border-bottom:1px solid var(--line);padding:12px 16px;display:flex;flex-wrap:wrap;gap:10px;align-items:center}
h1{font-size:16px;margin:0 0 0 auto}
input{font:inherit;padding:8px 12px;border:1px solid var(--line);border-radius:10px;background:var(--bg);color:var(--ink);min-width:220px}
.tabs{display:flex;gap:6px;flex-wrap:wrap}.tabs button{font:inherit;border:1px solid var(--line);background:var(--bg);color:var(--ink);padding:6px 12px;border-radius:999px;cursor:pointer}
.tabs button.on{background:var(--acc);color:#fff;border-color:var(--acc)}
main{padding:16px}.wrap{overflow:auto;background:var(--card);border:1px solid var(--line);border-radius:12px;max-height:calc(100vh - 120px)}
table{border-collapse:collapse;width:100%;font-size:14px}th,td{padding:8px 10px;border-bottom:1px solid var(--line);white-space:nowrap;text-align:start}
th{position:sticky;top:0;background:var(--card);cursor:pointer;user-select:none;font-weight:600}th:hover{color:var(--acc)}
mark{background:var(--hl);color:inherit}.count{color:var(--muted);font-size:13px}
</style></head><body>
<header><h1>%TITLE%</h1><div class="tabs" id="tabs"></div><input id="q" placeholder="جست‌وجو در جدول…" aria-label="جست‌وجو"><span class="count" id="count"></span></header>
<main><div class="wrap"><table id="t"></table></div></main>
<script>
const SHEETS=%DATA%;let cur=0,sortCol=-1,asc=true;
const tabs=document.getElementById('tabs'),q=document.getElementById('q'),t=document.getElementById('t'),count=document.getElementById('count');
function esc(s){return String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]))}
function hl(s,k){s=esc(s);if(!k)return s;const i=s.toLowerCase().indexOf(k.toLowerCase());return i<0?s:s.slice(0,i)+'<mark>'+s.slice(i,i+k.length)+'</mark>'+s.slice(i+k.length)}
function num(v){const n=parseFloat(String(v).replace(/[۰-۹]/g,d=>'۰۱۲۳۴۵۶۷۸۹'.indexOf(d)).replace(/,/g,''));return isNaN(n)?null:n}
function draw(){const sh=SHEETS[cur];if(!sh||!sh.rows.length){t.innerHTML='<tr><td>این شیت خالی است</td></tr>';count.textContent='';return}
const head=sh.rows[0],k=q.value.trim();let rows=sh.rows.slice(1);
if(k)rows=rows.filter(r=>r.some(c=>String(c).toLowerCase().includes(k.toLowerCase())));
if(sortCol>=0)rows=rows.slice().sort((a,b)=>{const x=a[sortCol]??'',y=b[sortCol]??'',nx=num(x),ny=num(y);const r=nx!==null&&ny!==null?nx-ny:String(x).localeCompare(String(y),'fa');return asc?r:-r});
t.innerHTML='<thead><tr>'+head.map((h,i)=>'<th data-i="'+i+'">'+esc(h)+(i===sortCol?(asc?' ▲':' ▼'):'')+'</th>').join('')+'</tr></thead><tbody>'+rows.map(r=>'<tr>'+head.map((_,i)=>'<td>'+hl(r[i]??'',k)+'</td>').join('')+'</tr>').join('')+'</tbody>';
count.textContent=rows.length.toLocaleString('fa-IR')+' ردیف'}
t.addEventListener('click',e=>{const th=e.target.closest('th');if(!th)return;const i=+th.dataset.i;asc=sortCol===i?!asc:true;sortCol=i;draw()});
q.addEventListener('input',draw);
SHEETS.forEach((s,i)=>{const b=document.createElement('button');b.textContent=s.name;b.onclick=()=>{cur=i;sortCol=-1;[...tabs.children].forEach(x=>x.classList.remove('on'));b.classList.add('on');draw()};tabs.appendChild(b)});
tabs.firstChild&&tabs.firstChild.classList.add('on');draw();
</script></body></html>"""
}
