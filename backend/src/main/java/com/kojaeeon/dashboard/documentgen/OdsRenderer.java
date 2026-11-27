package com.kojaeeon.dashboard.documentgen;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.*;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.springframework.stereotype.Component;
import org.w3c.dom.*;

/** ODS의 서식·고정 문구를 보존하고 이름 범위에 값을 입력합니다. 외부 Office 프로그램 없이 JDK XML/ZIP만 사용합니다. */
@Component
public class OdsRenderer {

  static final String TABLE = "urn:oasis:names:tc:opendocument:xmlns:table:1.0";
  static final String OFFICE = "urn:oasis:names:tc:opendocument:xmlns:office:1.0";
  static final String TEXT = "urn:oasis:names:tc:opendocument:xmlns:text:1.0";
  static final String DRAW = "urn:oasis:names:tc:opendocument:xmlns:drawing:1.0";
  static final String XLINK = "http://www.w3.org/1999/xlink";
  static final String SVG = "urn:oasis:names:tc:opendocument:xmlns:svg-compatible:1.0";
  static final String MANIFEST = "urn:oasis:names:tc:opendocument:xmlns:manifest:1.0";
  static final String MIME = "application/vnd.oasis.opendocument.spreadsheet";
  static final Set<String> REQUIRED = Set.of(
    "REPORT_TITLE",
    "PROJECT_NAME",
    "AUTHOR",
    "REPORT_DATE",
    "RUN_ID",
    "REVIEW_NOTE",
    "SOURCE_NOTE",
    "CASE_ROW",
    "STEP_ROW",
    "ACTION_ROW",
    "EVIDENCE_BLOCK",
    "DURATION_TOTAL",
    "CASE_TOTAL",
    "CASE_PASSED",
    "CASE_FAILED",
    "CASE_SKIPPED",
    "CASE_OTHER",
    "STEP_TOTAL",
    "STEP_PASSED",
    "STEP_FAILED",
    "STEP_SKIPPED",
    "STEP_OTHER"
  );

  record Address(String sheet, int row, int col, int endRow, int endCol) {}

  record Package(Map<String, byte[]> entries, Document content, Map<String, Address> ranges) {}

  public void validate(byte[] bytes) {
    open(bytes);
  }

  private Package open(byte[] bytes) {
    if (bytes.length > 2 * 1024 * 1024) throw new IllegalArgumentException(
      "ODS 양식은 2MB 이하로 등록하세요."
    );
    var entries = new LinkedHashMap<String, byte[]>();
    int total = 0;
    try (var zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
      for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
        String name = entry.getName();
        if (entry.isDirectory()) continue;
        if (
          name.startsWith("/") ||
          name.contains("\\") ||
          Arrays.asList(name.split("/")).contains("..") ||
          name.toLowerCase(Locale.ROOT).contains("scripts/") ||
          entries.containsKey(name)
        ) throw new IllegalArgumentException("허용하지 않는 ODS 내부 경로입니다.");
        byte[] data = zip.readNBytes(20 * 1024 * 1024 + 1);
        total += data.length;
        if (total > 20 * 1024 * 1024 || entries.size() >= 200) throw new IllegalArgumentException(
          "ODS 내부 파일이 너무 큽니다."
        );
        entries.put(name, data);
      }
      if (
        !MIME.equals(
          new String(entries.getOrDefault("mimetype", new byte[0]), StandardCharsets.UTF_8)
        ) ||
        !entries.containsKey("content.xml") ||
        !entries.containsKey("META-INF/manifest.xml")
      ) throw new IllegalArgumentException("올바른 ODS 파일을 등록하세요.");
      var content = xml(entries.get("content.xml"));
      for (var sheet : elements(content, TABLE, "table")) flattenRows(sheet);
      if (
        content.getElementsByTagNameNS(OFFICE, "scripts").getLength() > 0
      ) throw new IllegalArgumentException("스크립트를 포함한 양식은 지원하지 않습니다.");
      // xlink는 요소가 아닌 속성이므로 전체 요소에서 연결을 검사합니다.
      for (int i = 0; i < content.getElementsByTagName("*").getLength(); i++) {
        var e = (Element) content.getElementsByTagName("*").item(i);
        String href = e.getAttributeNS(XLINK, "href");
        if (
          !href.isEmpty() &&
          !href.startsWith("#") &&
          !entries.containsKey(href.replaceFirst("^\\./", ""))
        ) throw new IllegalArgumentException("외부 리소스 연결이 없는 ODS 양식을 사용하세요.");
      }
      var ranges = new LinkedHashMap<String, Address>();
      for (var named : elements(content, TABLE, "named-range")) {
        String name = named.getAttributeNS(TABLE, "name");
        if (!REQUIRED.contains(name)) continue;
        if (
          ranges.put(name, address(named.getAttributeNS(TABLE, "cell-range-address"))) != null
        ) throw new IllegalArgumentException("중복 이름 범위입니다: " + name);
      }
      var missing = new TreeSet<>(REQUIRED);
      missing.removeAll(ranges.keySet());
      if (!missing.isEmpty()) throw new IllegalArgumentException(
        "필수 이름 범위를 유지하세요: " + String.join(", ", missing)
      );
      var pack = new Package(entries, content, ranges);
      for (var range : ranges.values()) {
        var target = cell(table(content, range.sheet()), range.row(), range.col());
        if (!target.getLocalName().equals("table-cell")) throw new IllegalArgumentException(
          "이름 범위의 시작은 병합 셀의 왼쪽 위 셀이어야 합니다."
        );
      }
      for (var check : Map.of("CASE_ROW", 8, "STEP_ROW", 11, "ACTION_ROW", 10).entrySet()) {
        var range = ranges.get(check.getKey());
        if (
          range.row() != range.endRow() || range.endCol() - range.col() + 1 != check.getValue()
        ) throw new IllegalArgumentException(
          check.getKey() + "의 열 개수와 한 행 구조를 유지하세요."
        );
      }
      if (
        Set.of(
          ranges.get("CASE_ROW").sheet(),
          ranges.get("STEP_ROW").sheet(),
          ranges.get("ACTION_ROW").sheet(),
          ranges.get("EVIDENCE_BLOCK").sheet()
        ).size() != 4
      ) throw new IllegalArgumentException("반복표와 증적은 각각 별도 시트를 사용하세요.");
      return pack;
    } catch (IllegalArgumentException e) {
      throw e;
    } catch (Exception e) {
      throw new IllegalArgumentException(
        "ODS 양식을 읽지 못했습니다. 기본 양식을 수정해 등록하세요.",
        e
      );
    }
  }

  public byte[] render(
    byte[] template,
    DocumentModel model,
    UiTestDocumentSource source,
    boolean images
  ) throws IOException {
    var pack = open(template);
    // 요약은 생성 시점의 스냅샷입니다. 기존 예시 수식은 계산값으로 바꿔 잘못된 재계산을 막습니다.
    scalar(pack, "REPORT_TITLE", model.title());
    scalar(pack, "PROJECT_NAME", model.project());
    scalar(pack, "AUTHOR", model.author());
    scalar(pack, "REPORT_DATE", model.date());
    scalar(pack, "RUN_ID", model.runId().isBlank() ? "해당 없음" : model.runId());
    scalar(pack, "REVIEW_NOTE", model.reviewNote());
    scalar(
      pack,
      "SOURCE_NOTE",
      model.source() +
        " · " +
        model.status() +
        (model.warnings().isEmpty() ? "" : " · " + String.join(" / ", model.warnings()))
    );
    scalar(
      pack,
      "DURATION_TOTAL",
      model.actions().stream().mapToLong(DocumentModel.ActionRow::durationMs).sum()
    );
    counts(pack, "CASE_", model.cases().stream().map(DocumentModel.CaseRow::status).toList());
    counts(pack, "STEP_", model.steps().stream().map(DocumentModel.StepRow::status).toList());
    rows(
      pack,
      "CASE_ROW",
      model
        .cases()
        .stream()
        .map(c ->
          List.<Object>of(
            c.id(),
            c.title(),
            c.precondition(),
            c.status(),
            c.stepCount(),
            c.assertions(),
            c.durationMs(),
            ""
          )
        )
        .toList()
    );
    rows(
      pack,
      "STEP_ROW",
      model
        .steps()
        .stream()
        .map(s ->
          List.<Object>of(
            s.caseId(),
            s.order(),
            s.id(),
            s.title(),
            s.expected(),
            s.actual(),
            s.status(),
            s.durationMs(),
            s.actionRange(),
            String.join(", ", s.evidenceIds()),
            s.assertions()
          )
        )
        .toList()
    );
    rows(
      pack,
      "ACTION_ROW",
      model
        .actions()
        .stream()
        .map(a ->
          List.<Object>of(
            a.number(),
            a.caseId(),
            a.stepId(),
            a.action(),
            Objects.requireNonNullElse(a.target(), ""),
            a.status(),
            a.action().startsWith("assert_") ? a.status() : "해당 없음",
            a.durationMs(),
            String.join(", ", a.artifacts()),
            Objects.requireNonNullElse(a.error(), "")
          )
        )
        .toList()
    );
    evidence(pack, model, source, images);
    // 계산 범위를 가리키던 Excel 인쇄 이름은 반복 행 수와 다를 수 있어 실제 표 범위로 정리합니다.
    for (var named : elements(pack.content(), TABLE, "named-range")) {
      if (Set.of("Print_Area", "Print_Titles").contains(named.getAttributeNS(TABLE, "name"))) named
        .getParentNode()
        .removeChild(named);
    }
    pack.entries().put("content.xml", bytes(pack.content()));
    var manifest = xml(pack.entries().get("META-INF/manifest.xml"));
    for (var item : elements(manifest, MANIFEST, "file-entry")) {
      String path = item.getAttributeNS(MANIFEST, "full-path");
      if (!path.equals("/") && !pack.entries().containsKey(path) && !path.endsWith("/")) item
        .getParentNode()
        .removeChild(item);
    }
    for (String path : pack.entries().keySet())
      if (path.startsWith("Pictures/generated-")) {
        var item = manifest.createElementNS(MANIFEST, "manifest:file-entry");
        item.setAttributeNS(MANIFEST, "manifest:full-path", path);
        item.setAttributeNS(MANIFEST, "manifest:media-type", "image/png");
        manifest.getDocumentElement().appendChild(item);
      }
    pack.entries().put("META-INF/manifest.xml", bytes(manifest));
    var output = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(output, StandardCharsets.UTF_8)) {
      byte[] mime = MIME.getBytes(StandardCharsets.UTF_8);
      var entry = new ZipEntry("mimetype");
      var crc = new CRC32();
      crc.update(mime);
      entry.setMethod(ZipEntry.STORED);
      entry.setSize(mime.length);
      entry.setCrc(crc.getValue());
      zip.putNextEntry(entry);
      zip.write(mime);
      zip.closeEntry();
      for (var item : pack.entries().entrySet())
        if (!item.getKey().equals("mimetype")) {
          zip.putNextEntry(new ZipEntry(item.getKey()));
          zip.write(item.getValue());
          zip.closeEntry();
        }
    }
    return output.toByteArray();
  }

  private void counts(Package pack, String prefix, List<String> statuses) {
    scalar(pack, prefix + "TOTAL", statuses.size());
    for (var entry : Map.of("PASSED", "성공", "FAILED", "실패", "SKIPPED", "건너뜀").entrySet())
      scalar(
        pack,
        prefix + entry.getKey(),
        statuses.stream().filter(entry.getValue()::equals).count()
      );
    scalar(
      pack,
      prefix + "OTHER",
      statuses
        .stream()
        .filter(s -> !Set.of("성공", "실패", "건너뜀").contains(s))
        .count()
    );
  }

  private void scalar(Package pack, String name, Object value) {
    var a = pack.ranges().get(name);
    value(cell(table(pack.content(), a.sheet()), a.row(), a.col()), value);
  }

  private void rows(Package pack, String name, List<List<Object>> values) {
    var a = pack.ranges().get(name);
    var sheet = table(pack.content(), a.sheet());
    Element prototype = (Element) row(sheet, a.row()).cloneNode(true);
    removeTail(sheet, a.row());
    var data = values.isEmpty()
      ? List.of(Collections.<Object>nCopies(a.endCol() - a.col() + 1, ""))
      : values;
    for (var record : data) {
      var clone = (Element) prototype.cloneNode(true);
      clone.removeAttributeNS(TABLE, "number-rows-repeated");
      appendRow(sheet, clone);
      for (int c = 0; c < record.size(); c++) value(cellInRow(clone, a.col() + c), record.get(c));
    }
    sheet.setAttributeNS(
      TABLE,
      "table:print-ranges",
      rangeAddress(a.sheet(), 1, 1, a.row() + data.size() - 1, a.endCol())
    );
  }

  private void evidence(
    Package pack,
    DocumentModel model,
    UiTestDocumentSource source,
    boolean images
  ) throws IOException {
    var a = pack.ranges().get("EVIDENCE_BLOCK");
    var sheet = table(pack.content(), a.sheet());
    // 기본 양식의 예시 이미지는 데이터 증적과 섞이지 않도록 제거합니다. 다른 시트의 로고는 보존합니다.
    for (var frame : elements(sheet, DRAW, "frame")) frame.getParentNode().removeChild(frame);
    var prototype = (Element) row(sheet, a.row()).cloneNode(true);
    var imageRow = (Element) row(sheet, a.row() + 2).cloneNode(true);
    removeTail(sheet, a.row());
    var list = images ? model.evidence() : List.<DocumentModel.Evidence>of();
    int index = a.row();
    long totalBytes = 0;
    if (list.isEmpty()) {
      appendRow(sheet, prototype);
      value(cellInRow(prototype, a.col()), "포함할 증적이 없습니다.");
    }
    for (var image : list) {
      var heading = (Element) prototype.cloneNode(true);
      appendRow(sheet, heading);
      value(
        cellInRow(heading, a.col()),
        image.id() + " / " + image.caseId() + " / " + image.stepId() + " / " + image.caption()
      );
      index++;
      var caption = (Element) prototype.cloneNode(true);
      appendRow(sheet, caption);
      value(cellInRow(caption, a.col()), image.file());
      index++;
      var imageStart = (Element) imageRow.cloneNode(true);
      imageStart.removeAttributeNS(TABLE, "number-rows-repeated");
      appendRow(sheet, imageStart);
      var anchor = cellInRow(imageStart, a.col());
      value(anchor, "");
      byte[] png = source.image(model.runId(), image.file());
      totalBytes += png.length;
      if (totalBytes > 40 * 1024 * 1024) throw new IllegalArgumentException(
        "포함할 증적은 전체 40MB 이하로 선택하세요."
      );
      if (
        png.length < 8 || png[0] != (byte) 137 || png[1] != 80 || png[2] != 78 || png[3] != 71
      ) throw new IllegalArgumentException("PNG 증적만 삽입할 수 있습니다: " + image.file());
      String path = "Pictures/generated-" + image.id() + ".png";
      pack.entries().put(path, png);
      var frame = pack.content().createElementNS(DRAW, "draw:frame");
      frame.setAttributeNS(DRAW, "draw:name", image.id());
      double width = 19,
        height = 6.7;
      try (
        var input = javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(png))
      ) {
        var readers = javax.imageio.ImageIO.getImageReaders(input);
        if (!readers.hasNext()) throw new IllegalArgumentException("증적 PNG를 읽지 못했습니다.");
        var reader = readers.next();
        try {
          reader.setInput(input);
          int w = reader.getWidth(0),
            h = reader.getHeight(0);
          double scale = Math.min(19.0 / w, 6.7 / h);
          width = w * scale;
          height = h * scale;
        } finally {
          reader.dispose();
        }
      }
      frame.setAttributeNS(SVG, "svg:width", String.format(Locale.ROOT, "%.3fcm", width));
      frame.setAttributeNS(SVG, "svg:height", String.format(Locale.ROOT, "%.3fcm", height));
      frame.setAttributeNS(SVG, "svg:x", "0cm");
      frame.setAttributeNS(SVG, "svg:y", "0cm");
      var drawing = pack.content().createElementNS(DRAW, "draw:image");
      drawing.setAttributeNS(XLINK, "xlink:href", path);
      drawing.setAttributeNS(XLINK, "xlink:type", "simple");
      drawing.setAttributeNS(XLINK, "xlink:show", "embed");
      drawing.setAttributeNS(XLINK, "xlink:actuate", "onLoad");
      frame.appendChild(drawing);
      anchor.appendChild(frame);
      for (int r = 0; r < 11; r++) {
        var blank = (Element) imageRow.cloneNode(true);
        appendRow(sheet, blank);
        value(cellInRow(blank, a.col()), "");
      }
      index += 12;
    }
    sheet.setAttributeNS(
      TABLE,
      "table:print-ranges",
      rangeAddress(a.sheet(), 1, 1, Math.max(index, a.row()), a.endCol())
    );
  }

  private void removeTail(Element sheet, int from) {
    row(sheet, from); // 반복 행을 경계에서 분할합니다.
    int number = 1;
    for (var row : direct(sheet, "table-row")) {
      int count = repeat(row, "number-rows-repeated");
      if (number >= from) sheet.removeChild(row);
      number += count;
    }
  }

  /** Calc가 만든 헤더/행 그룹도 같은 이름 범위로 접근할 수 있게 펼칩니다. */
  private static void flattenRows(Element parent) {
    for (Node node = parent.getFirstChild(); node != null; ) {
      Node next = node.getNextSibling();
      if (
        node instanceof Element e &&
        TABLE.equals(e.getNamespaceURI()) &&
        Set.of("table-header-rows", "table-rows", "table-row-group").contains(e.getLocalName())
      ) {
        flattenRows(e);
        while (e.hasChildNodes()) parent.insertBefore(e.getFirstChild(), e);
        parent.removeChild(e);
      }
      node = next;
    }
  }

  private static void appendRow(Element sheet, Element row) {
    var expressions = direct(sheet, "named-expressions");
    sheet.insertBefore(row, expressions.isEmpty() ? null : expressions.getFirst());
  }

  private static Address address(String text) {
    String[] parts = text.split(":");
    var pattern = Pattern.compile("^(.*)\\.\\$?([A-Z]+)\\$?(\\d+)$");
    var first = pattern.matcher(parts[0]);
    if (!first.matches()) throw new IllegalArgumentException("지원하지 않는 이름 범위: " + text);
    String sheet = first.group(1).replaceFirst("^\\$", "");
    if (sheet.startsWith("'") && sheet.endsWith("'")) sheet = sheet
      .substring(1, sheet.length() - 1)
      .replace("''", "'");
    int col = column(first.group(2)),
      row = Integer.parseInt(first.group(3));
    var last = Pattern.compile("(?:.*\\.)?\\$?([A-Z]+)\\$?(\\d+)$").matcher(
      parts[parts.length - 1]
    );
    if (!last.matches()) throw new IllegalArgumentException("이름 범위 끝을 확인하세요.");
    int endCol = column(last.group(1)),
      endRow = Integer.parseInt(last.group(2));
    if (
      row < 1 ||
      row > 1000 ||
      col < 1 ||
      col > 100 ||
      endRow < row ||
      endRow > 2000 ||
      endCol < col ||
      endCol > 100
    ) throw new IllegalArgumentException("이름 범위는 2000행·100열 안에 지정하세요.");
    return new Address(sheet, row, col, endRow, endCol);
  }

  private static int column(String letters) {
    int value = 0;
    for (char c : letters.toCharArray()) value = value * 26 + c - 'A' + 1;
    return value;
  }

  private static String col(int number) {
    String value = "";
    while (number > 0) {
      number--;
      value = (char) ('A' + (number % 26)) + value;
      number /= 26;
    }
    return value;
  }

  private static String rangeAddress(String sheet, int row, int col, int endRow, int endCol) {
    String name = "'" + sheet.replace("'", "''") + "'.";
    return name + "$" + col(col) + "$" + row + ":" + name + "$" + col(endCol) + "$" + endRow;
  }

  private static Element table(Document doc, String name) {
    return elements(doc, TABLE, "table")
      .stream()
      .filter(t -> name.equals(t.getAttributeNS(TABLE, "name")))
      .findFirst()
      .orElseThrow(() -> new IllegalArgumentException("양식 시트가 없습니다: " + name));
  }

  private static Element row(Element sheet, int number) {
    return indexed(sheet, number, true);
  }

  private static Element cell(Element sheet, int row, int col) {
    return cellInRow(row(sheet, row), col);
  }

  private static Element cellInRow(Element row, int col) {
    return indexed(row, col, false);
  }

  private static Element indexed(Element parent, int target, boolean rows) {
    String attribute = rows ? "number-rows-repeated" : "number-columns-repeated";
    int start = 1;
    var nodes = new ArrayList<Element>();
    for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) if (
      n instanceof Element e &&
      TABLE.equals(e.getNamespaceURI()) &&
      (rows
        ? e.getLocalName().equals("table-row")
        : Set.of("table-cell", "covered-table-cell").contains(e.getLocalName()))
    ) nodes.add(e);
    for (var e : nodes) {
      int count = repeat(e, attribute);
      if (target >= start && target < start + count) {
        if (target > start) {
          var before = (Element) e.cloneNode(true);
          before.setAttributeNS(TABLE, "table:" + attribute, String.valueOf(target - start));
          parent.insertBefore(before, e);
        }
        if (target < start + count - 1) {
          var after = (Element) e.cloneNode(true);
          after.setAttributeNS(
            TABLE,
            "table:" + attribute,
            String.valueOf(start + count - target - 1)
          );
          parent.insertBefore(after, e.getNextSibling());
        }
        e.removeAttributeNS(TABLE, attribute);
        return e;
      }
      start += count;
    }
    while (start <= target) {
      var e = parent
        .getOwnerDocument()
        .createElementNS(TABLE, rows ? "table:table-row" : "table:table-cell");
      if (rows) appendRow(parent, e);
      else parent.appendChild(e);
      if (start++ == target) return e;
    }
    throw new IllegalArgumentException("양식의 행·열을 확인하세요.");
  }

  private static int repeat(Element e, String attr) {
    String text = e.getAttributeNS(TABLE, attr);
    return text.isEmpty() ? 1 : Integer.parseInt(text);
  }

  private static List<Element> direct(Element node, String local) {
    var out = new ArrayList<Element>();
    for (Node n = node.getFirstChild(); n != null; n = n.getNextSibling()) if (
      n instanceof Element e && TABLE.equals(e.getNamespaceURI()) && e.getLocalName().equals(local)
    ) out.add(e);
    return out;
  }

  private static List<Element> elements(Node node, String ns, String local) {
    NodeList list =
      node instanceof Document d
        ? d.getElementsByTagNameNS(ns, local)
        : ((Element) node).getElementsByTagNameNS(ns, local);
    var out = new ArrayList<Element>();
    for (int i = 0; i < list.getLength(); i++) out.add((Element) list.item(i));
    return out;
  }

  private static void value(Element cell, Object value) {
    cell.removeAttributeNS(TABLE, "formula");
    for (String name : List.of(
      "value",
      "string-value",
      "date-value",
      "time-value",
      "boolean-value",
      "value-type"
    ))
      cell.removeAttributeNS(OFFICE, name);
    while (cell.hasChildNodes()) cell.removeChild(cell.getFirstChild());
    boolean numeric = value instanceof Number;
    cell.setAttributeNS(OFFICE, "office:value-type", numeric ? "float" : "string");
    if (numeric) cell.setAttributeNS(OFFICE, "office:value", value.toString());
    var p = cell.getOwnerDocument().createElementNS(TEXT, "text:p");
    p.setTextContent(Objects.toString(value, ""));
    cell.appendChild(p);
  }

  static Document xml(byte[] data) {
    try {
      var factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
      factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      return factory.newDocumentBuilder().parse(new ByteArrayInputStream(data));
    } catch (Exception e) {
      throw new IllegalArgumentException("ODS XML을 읽지 못했습니다.", e);
    }
  }

  private static byte[] bytes(Document doc) {
    try {
      var factory = TransformerFactory.newInstance();
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
      var transformer = factory.newTransformer();
      transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
      var out = new ByteArrayOutputStream();
      transformer.transform(new DOMSource(doc), new StreamResult(out));
      return out.toByteArray();
    } catch (Exception e) {
      throw new IllegalStateException("ODS XML을 저장하지 못했습니다.", e);
    }
  }
}
