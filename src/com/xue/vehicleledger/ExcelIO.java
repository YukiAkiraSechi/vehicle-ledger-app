package com.xue.vehicleledger;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import javax.xml.parsers.DocumentBuilderFactory;

/**
 * Minimal dependency-free .xlsx writer/reader (plus CSV reader).
 *
 * Writer: inline strings, numeric cells, a styled header row and
 * column widths. Reader: sharedStrings, inlineStr, cached formula
 * values, booleans and Excel date serials (detected via styles).
 * Pure Java (DOM + zip) so it runs identically on Android and on a
 * desktop JVM for host-side round-trip tests.
 */
public final class ExcelIO {
    private ExcelIO() {}

    /** One worksheet. Cell values are String, Double or null. */
    public static final class Sheet {
        public final String name;
        public final List<List<Object>> rows = new ArrayList<>();
        /** Optional column widths (Excel units); null = defaults. */
        public double[] widths;

        public Sheet(String name) { this.name = name; }

        public Sheet row(Object... cells) {
            List<Object> r = new ArrayList<>();
            Collections.addAll(r, cells);
            rows.add(r);
            return this;
        }
    }

    // ---------------- writer ----------------

    public static void writeXlsx(OutputStream out, List<Sheet> sheets) throws IOException {
        if (sheets == null || sheets.isEmpty())
            throw new IOException("没有可导出的工作表");
        List<String> names = uniqueSheetNames(sheets);
        ZipOutputStream zip = new ZipOutputStream(out);
        try {
            put(zip, "[Content_Types].xml", contentTypes(sheets.size()));
            put(zip, "_rels/.rels",
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>");
            put(zip, "xl/workbook.xml", workbook(names));
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size()));
            put(zip, "xl/styles.xml", styles());
            for (int i = 0; i < sheets.size(); i++)
                put(zip, "xl/worksheets/sheet" + (i + 1) + ".xml", sheetXml(sheets.get(i)));
        } finally {
            zip.finish();
            zip.flush();
        }
    }

    private static void put(ZipOutputStream zip, String name, String xml) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(xml.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String contentTypes(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">")
          .append("<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>")
          .append("<Default Extension=\"xml\" ContentType=\"application/xml\"/>")
          .append("<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>")
          .append("<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>");
        for (int i = 1; i <= sheetCount; i++)
            sb.append("<Override PartName=\"/xl/worksheets/sheet").append(i)
              .append(".xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>");
        return sb.append("</Types>").toString();
    }

    private static String workbook(List<String> names) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" ")
          .append("xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><sheets>");
        for (int i = 0; i < names.size(); i++)
            sb.append("<sheet name=\"").append(esc(names.get(i)))
              .append("\" sheetId=\"").append(i + 1)
              .append("\" r:id=\"rId").append(i + 1).append("\"/>");
        return sb.append("</sheets></workbook>").toString();
    }

    private static String workbookRels(int sheetCount) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">");
        for (int i = 1; i <= sheetCount; i++)
            sb.append("<Relationship Id=\"rId").append(i)
              .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet")
              .append(i).append(".xml\"/>");
        sb.append("<Relationship Id=\"rId").append(sheetCount + 1)
          .append("\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>");
        return sb.append("</Relationships>").toString();
    }

    /** Style 0 = default, 1 = header (bold white on accent fill),
        2 = money number, 3 = bold money (totals). */
    private static String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
            + "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.##\"/></numFmts>"
            + "<fonts count=\"2\">"
            + "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>"
            + "<font><b/><sz val=\"11\"/><color rgb=\"FFFFFFFF\"/><name val=\"Calibri\"/></font>"
            + "</fonts>"
            + "<fills count=\"3\">"
            + "<fill><patternFill patternType=\"none\"/></fill>"
            + "<fill><patternFill patternType=\"gray125\"/></fill>"
            + "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF2F5496\"/><bgColor rgb=\"FF2F5496\"/></patternFill></fill>"
            + "</fills>"
            + "<borders count=\"1\"><border/></borders>"
            + "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>"
            + "<cellXfs count=\"4\">"
            + "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>"
            + "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>"
            + "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>"
            + "<xf numFmtId=\"164\" fontId=\"1\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\" applyFill=\"1\"/>"
            + "</cellXfs>"
            + "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>"
            + "</styleSheet>";
    }

    private static String sheetXml(Sheet sheet) {
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
          .append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">");
        int cols = 0;
        for (List<Object> r : sheet.rows) cols = Math.max(cols, r.size());
        if (cols > 0) {
            sb.append("<cols>");
            for (int c = 0; c < cols; c++) {
                double w = sheet.widths != null && c < sheet.widths.length
                        ? sheet.widths[c] : 16;
                sb.append("<col min=\"").append(c + 1).append("\" max=\"").append(c + 1)
                  .append("\" width=\"").append(w).append("\" customWidth=\"1\"/>");
            }
            sb.append("</cols>");
        }
        sb.append("<sheetData>");
        for (int r = 0; r < sheet.rows.size(); r++) {
            List<Object> row = sheet.rows.get(r);
            sb.append("<row r=\"").append(r + 1).append("\">");
            for (int c = 0; c < row.size(); c++) {
                Object v = row.get(c);
                if (v == null) continue;
                String ref = colName(c) + (r + 1);
                if (v instanceof Number) {
                    double d = ((Number) v).doubleValue();
                    if (Double.isNaN(d) || Double.isInfinite(d)) continue;
                    sb.append("<c r=\"").append(ref).append("\" s=\"")
                      .append(r == 0 ? 3 : 2).append("\"><v>")
                      .append(num(d)).append("</v></c>");
                } else {
                    String s = String.valueOf(v);
                    if (s.isEmpty()) continue;
                    sb.append("<c r=\"").append(ref).append("\" t=\"inlineStr\"");
                    if (r == 0) sb.append(" s=\"1\"");
                    sb.append("><is><t xml:space=\"preserve\">")
                      .append(esc(s)).append("</t></is></c>");
                }
            }
            sb.append("</row>");
        }
        return sb.append("</sheetData></worksheet>").toString();
    }

    private static String num(double d) {
        if (d == Math.floor(d) && Math.abs(d) < 1e15)
            return String.valueOf((long) d);
        return String.valueOf(d);
    }

    private static String colName(int col) {
        StringBuilder sb = new StringBuilder();
        int c = col + 1;
        while (c > 0) {
            int rem = (c - 1) % 26;
            sb.insert(0, (char) ('A' + rem));
            c = (c - 1) / 26;
        }
        return sb.toString();
    }

    private static int colIndex(String ref) {
        int idx = 0;
        for (int i = 0; i < ref.length(); i++) {
            char ch = ref.charAt(i);
            if (ch >= 'A' && ch <= 'Z') idx = idx * 26 + (ch - 'A' + 1);
            else if (ch >= 'a' && ch <= 'z') idx = idx * 26 + (ch - 'a' + 1);
            else break;
        }
        return idx - 1;
    }

    private static String esc(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&apos;"); break;
                default:
                    if (ch >= 0x20 || ch == '\n' || ch == '\t') sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static List<String> uniqueSheetNames(List<Sheet> sheets) {
        List<String> names = new ArrayList<>();
        Set<String> used = new HashSet<>();
        for (Sheet s : sheets) {
            String base = sanitizeSheetName(s.name);
            String name = base;
            int n = 2;
            while (!used.add(name.toLowerCase(Locale.ROOT))) {
                String suffix = " (" + n++ + ")";
                int max = 31 - suffix.length();
                name = (base.length() > max ? base.substring(0, max) : base) + suffix;
            }
            names.add(name);
        }
        return names;
    }

    static String sanitizeSheetName(String name) {
        if (name == null) name = "";
        name = name.replaceAll("[\\\\/?*\\[\\]:]", " ").trim();
        if (name.isEmpty()) name = "账本";
        if (name.length() > 31) name = name.substring(0, 31).trim();
        return name.isEmpty() ? "账本" : name;
    }

    // ---------------- reader ----------------

    /** Parsed sheet: all cells as strings ("" for empty). */
    public static final class ParsedSheet {
        public final String name;
        public final List<List<String>> rows = new ArrayList<>();
        ParsedSheet(String name) { this.name = name; }
    }

    private static final int MAX_ENTRY_BYTES = 32 * 1024 * 1024;

    public static List<ParsedSheet> readXlsx(InputStream in) throws Exception {
        Map<String, byte[]> parts = new HashMap<>();
        ZipInputStream zip = new ZipInputStream(in);
        ZipEntry entry;
        byte[] buf = new byte[8192];
        while ((entry = zip.getNextEntry()) != null) {
            String name = entry.getName().replace('\\', '/');
            if (name.startsWith("/")) name = name.substring(1);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            int n;
            while ((n = zip.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() > MAX_ENTRY_BYTES)
                    throw new IOException("Excel 文件内容过大");
            }
            parts.put(name, bos.toByteArray());
        }
        if (parts.isEmpty())
            throw new IOException("不是有效的 .xlsx 文件");

        List<String> shared = parseSharedStrings(parts.get("xl/sharedStrings.xml"));
        Set<Integer> dateStyles = parseDateStyles(parts.get("xl/styles.xml"));

        // Sheet order + names from workbook.xml, targets from its rels.
        List<String[]> sheetRefs = new ArrayList<>(); // {name, partPath}
        byte[] workbookXml = parts.get("xl/workbook.xml");
        if (workbookXml != null) {
            Map<String, String> rels = parseRels(parts.get("xl/_rels/workbook.xml.rels"));
            Document doc = parseXml(workbookXml);
            NodeList sheetEls = doc.getElementsByTagName("sheet");
            for (int i = 0; i < sheetEls.getLength(); i++) {
                Element el = (Element) sheetEls.item(i);
                String name = el.getAttribute("name");
                String rid = el.getAttribute("r:id");
                if (rid.isEmpty()) rid = el.getAttribute("id");
                String target = rels.get(rid);
                String path = target == null ? null : resolvePart("xl/", target);
                if (path == null || !parts.containsKey(path))
                    path = "xl/worksheets/sheet" + (i + 1) + ".xml";
                sheetRefs.add(new String[]{name.isEmpty() ? "工作表" + (i + 1) : name, path});
            }
        }
        if (sheetRefs.isEmpty()) {
            List<String> paths = new ArrayList<>();
            for (String p : parts.keySet())
                if (p.startsWith("xl/worksheets/") && p.endsWith(".xml")) paths.add(p);
            Collections.sort(paths);
            for (int i = 0; i < paths.size(); i++)
                sheetRefs.add(new String[]{"工作表" + (i + 1), paths.get(i)});
        }
        if (sheetRefs.isEmpty())
            throw new IOException("Excel 文件里没有工作表");

        List<ParsedSheet> result = new ArrayList<>();
        for (String[] ref : sheetRefs) {
            byte[] xml = parts.get(ref[1]);
            if (xml == null) continue;
            ParsedSheet sheet = new ParsedSheet(ref[0]);
            parseSheet(xml, shared, dateStyles, sheet);
            result.add(sheet);
        }
        if (result.isEmpty())
            throw new IOException("Excel 文件里没有可读取的工作表");
        return result;
    }

    private static String resolvePart(String base, String target) {
        if (target.startsWith("/")) return target.substring(1);
        // Resolve "." and ".." segments relative to base (e.g. "xl/").
        List<String> segs = new ArrayList<>();
        for (String s : (base + target).split("/")) {
            if (s.isEmpty() || s.equals(".")) continue;
            if (s.equals("..")) {
                if (!segs.isEmpty()) segs.remove(segs.size() - 1);
            } else segs.add(s);
        }
        StringBuilder sb = new StringBuilder();
        for (String s : segs) {
            if (sb.length() > 0) sb.append('/');
            sb.append(s);
        }
        return sb.toString();
    }

    private static Map<String, String> parseRels(byte[] xml) {
        Map<String, String> rels = new HashMap<>();
        if (xml == null) return rels;
        try {
            Document doc = parseXml(xml);
            NodeList els = doc.getElementsByTagName("Relationship");
            for (int i = 0; i < els.getLength(); i++) {
                Element el = (Element) els.item(i);
                rels.put(el.getAttribute("Id"), el.getAttribute("Target"));
            }
        } catch (Exception ignored) { }
        return rels;
    }

    private static List<String> parseSharedStrings(byte[] xml) {
        List<String> shared = new ArrayList<>();
        if (xml == null) return shared;
        try {
            Document doc = parseXml(xml);
            NodeList sis = doc.getElementsByTagName("si");
            for (int i = 0; i < sis.getLength(); i++)
                shared.add(concatText((Element) sis.item(i), "t"));
        } catch (Exception ignored) { }
        return shared;
    }

    /** Indexes (into cellXfs) whose number format is a date format. */
    private static Set<Integer> parseDateStyles(byte[] xml) {
        Set<Integer> dateStyles = new HashSet<>();
        if (xml == null) return dateStyles;
        try {
            Document doc = parseXml(xml);
            Map<Integer, String> custom = new HashMap<>();
            NodeList fmts = doc.getElementsByTagName("numFmt");
            for (int i = 0; i < fmts.getLength(); i++) {
                Element el = (Element) fmts.item(i);
                try {
                    custom.put(Integer.parseInt(el.getAttribute("numFmtId")),
                            el.getAttribute("formatCode"));
                } catch (NumberFormatException ignored) { }
            }
            NodeList xfsList = doc.getElementsByTagName("cellXfs");
            if (xfsList.getLength() == 0) return dateStyles;
            NodeList xfs = ((Element) xfsList.item(0)).getElementsByTagName("xf");
            for (int i = 0; i < xfs.getLength(); i++) {
                Element xf = (Element) xfs.item(i);
                int fmtId;
                try { fmtId = Integer.parseInt(xf.getAttribute("numFmtId")); }
                catch (NumberFormatException e) { continue; }
                if (isDateFormat(fmtId, custom.get(fmtId))) dateStyles.add(i);
            }
        } catch (Exception ignored) { }
        return dateStyles;
    }

    private static boolean isDateFormat(int fmtId, String code) {
        if ((fmtId >= 14 && fmtId <= 22) || (fmtId >= 27 && fmtId <= 36)
                || (fmtId >= 45 && fmtId <= 47) || fmtId == 50 || fmtId == 57)
            return true;
        if (code == null) return false;
        String c = code.toLowerCase(Locale.ROOT)
                .replaceAll("\"[^\"]*\"", "")
                .replaceAll("\\[[^\\]]*\\]", "");
        // Date tokens, but not a plain money/number format.
        return (c.contains("yyyy") || c.contains("yy") || c.contains("dd")
                || (c.contains("m") && (c.contains("d") || c.contains("y"))))
                && !c.contains("#,##0");
    }

    private static void parseSheet(byte[] xml, List<String> shared,
                                   Set<Integer> dateStyles, ParsedSheet sheet) throws Exception {
        Document doc = parseXml(xml);
        NodeList rowEls = doc.getElementsByTagName("row");
        Map<Integer, List<String>> byIndex = new LinkedHashMap<>();
        int maxRow = -1;
        for (int i = 0; i < rowEls.getLength(); i++) {
            Element rowEl = (Element) rowEls.item(i);
            int rowIdx = i;
            String rAttr = rowEl.getAttribute("r");
            if (!rAttr.isEmpty()) {
                try { rowIdx = Integer.parseInt(rAttr) - 1; }
                catch (NumberFormatException ignored) { }
            }
            List<String> cells = new ArrayList<>();
            NodeList cellEls = rowEl.getElementsByTagName("c");
            int nextCol = 0;
            for (int j = 0; j < cellEls.getLength(); j++) {
                Element c = (Element) cellEls.item(j);
                int col = nextCol;
                String ref = c.getAttribute("r");
                if (!ref.isEmpty()) {
                    int parsed = colIndex(ref);
                    if (parsed >= 0) col = parsed;
                }
                nextCol = col + 1;
                while (cells.size() <= col) cells.add("");
                cells.set(col, cellValue(c, shared, dateStyles));
            }
            byIndex.put(rowIdx, cells);
            maxRow = Math.max(maxRow, rowIdx);
        }
        for (int i = 0; i <= maxRow; i++) {
            List<String> cells = byIndex.get(i);
            sheet.rows.add(cells != null ? cells : new ArrayList<String>());
        }
    }

    private static String cellValue(Element c, List<String> shared, Set<Integer> dateStyles) {
        String type = c.getAttribute("t");
        if ("inlineStr".equals(type)) return concatText(c, "t");
        String v = childText(c, "v");
        if (v == null) {
            // Formula without cached value, or empty cell.
            return concatText(c, "t");
        }
        v = v.trim();
        if ("s".equals(type)) {
            try {
                int idx = Integer.parseInt(v);
                return idx >= 0 && idx < shared.size() ? shared.get(idx) : "";
            } catch (NumberFormatException e) { return ""; }
        }
        if ("str".equals(type) || "e".equals(type)) return v;
        if ("b".equals(type)) return "1".equals(v) ? "TRUE" : "FALSE";
        // Numeric: convert Excel date serials when the style says date.
        String styleAttr = c.getAttribute("s");
        if (!styleAttr.isEmpty()) {
            try {
                if (dateStyles.contains(Integer.parseInt(styleAttr))) {
                    double serial = Double.parseDouble(v);
                    String date = serialToDate(serial);
                    if (date != null) return date;
                }
            } catch (NumberFormatException ignored) { }
        }
        return v;
    }

    /** Excel serial (1900 system, incl. its leap-year bug) -> yyyy-MM-dd. */
    static String serialToDate(double serial) {
        if (serial < 1 || serial > 2958465) return null;
        long days = (long) Math.floor(serial);
        if (days > 59) days -= 1; // skip fictitious 1900-02-29
        Calendar cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        cal.clear();
        cal.set(1899, Calendar.DECEMBER, 31);
        cal.add(Calendar.DAY_OF_YEAR, (int) days);
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);
        fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
        return fmt.format(cal.getTime());
    }

    private static String childText(Element parent, String tag) {
        NodeList els = parent.getElementsByTagName(tag);
        if (els.getLength() == 0) return null;
        return els.item(0).getTextContent();
    }

    private static String concatText(Element parent, String tag) {
        NodeList els = parent.getElementsByTagName(tag);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < els.getLength(); i++)
            sb.append(els.item(i).getTextContent());
        return sb.toString();
    }

    private static Document parseXml(byte[] xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(false);
        factory.setExpandEntityReferences(false);
        try {
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        } catch (Exception ignored) { }
        try {
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        } catch (Exception ignored) { }
        return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
    }

    // ---------------- CSV reader ----------------

    public static ParsedSheet readCsv(byte[] bytes) {
        String text = new String(bytes, StandardCharsets.UTF_8);
        if (text.indexOf('\uFFFD') >= 0) {
            // Likely GBK (common for Chinese Excel CSV exports).
            try { text = new String(bytes, Charset.forName("GBK")); }
            catch (Exception ignored) { }
        }
        if (text.startsWith("\uFEFF")) text = text.substring(1);
        ParsedSheet sheet = new ParsedSheet("CSV");
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else inQuotes = false;
                } else field.append(ch);
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',' || ch == '\t' || ch == ';') {
                row.add(field.toString());
                field.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;
                row.add(field.toString());
                field.setLength(0);
                sheet.rows.add(row);
                row = new ArrayList<>();
            } else field.append(ch);
        }
        if (field.length() > 0 || !row.isEmpty()) {
            row.add(field.toString());
            sheet.rows.add(row);
        }
        return sheet;
    }

    /** Read all bytes from a stream with a size cap. */
    public static byte[] readAll(InputStream in, int maxBytes) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            bos.write(buf, 0, n);
            if (bos.size() > maxBytes)
                throw new IOException("文件过大，无法导入");
        }
        return bos.toByteArray();
    }
}
