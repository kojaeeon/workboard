package com.kojaeeon.dashboard.documentgen;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 선택한 양식과 데이터 스냅샷으로 ODS를 만들고 생성 이력을 디스크에 보관합니다. 재생성은 항상 새 파일입니다. */
@Service
public class DocumentGenerationService {

  public record Request(
    String templateId,
    String mode,
    String runId,
    String title,
    String project,
    String author,
    String reviewNote,
    Boolean includeEvidence
  ) {
    public Request {
      templateId = Objects.requireNonNullElse(templateId, "builtin");
      mode = Objects.requireNonNullElse(mode, "sample");
      runId = Objects.requireNonNullElse(runId, "");
      title = text(title, 200);
      project = text(project, 100);
      author = text(author, 100);
      reviewNote = text(reviewNote, 4000);
      includeEvidence = includeEvidence == null || includeEvidence;
      if (title.isBlank()) throw new IllegalArgumentException("문서 제목을 입력하세요.");
    }

    private static String text(String value, int limit) {
      String text = Objects.requireNonNullElse(value, "").strip();
      if (text.length() > limit) throw new IllegalArgumentException(
        "문서 입력 길이를 확인하세요. 최대 " + limit + "자입니다."
      );
      return text;
    }
  }

  public record Generated(
    String id,
    String title,
    String createdAt,
    String templateId,
    String templateVersion,
    String mode,
    String runId,
    String fileName,
    String status
  ) {}

  public record Result(Generated generation, DocumentModel document) {}

  private final Path root;
  private final ObjectMapper json;
  private final DocumentTemplates templates;
  private final UiTestDocumentSource source;
  private final OdsRenderer renderer;

  public DocumentGenerationService(
    @Value("${DASHBOARD_DOCUMENT_PATH:data/generated_documents}") String root,
    ObjectMapper json,
    DocumentTemplates templates,
    UiTestDocumentSource source,
    OdsRenderer renderer
  ) {
    this.root = Path.of(root).toAbsolutePath().normalize().resolve("runs");
    this.json = json;
    this.templates = templates;
    this.source = source;
    this.renderer = renderer;
  }

  public Result generate(Request request) throws IOException {
    var template = templates.info(request.templateId());
    var now = Instant.now();
    var document = source.model(
      request,
      now.atZone(ZoneId.of("Asia/Seoul")).toLocalDate().toString()
    );
    byte[] output = renderer.render(
      templates.read(template.id()),
      document,
      source,
      request.includeEvidence()
    );
    String id = UUID.randomUUID().toString();
    Path folder = root.resolve(id);
    Files.createDirectories(folder);
    var generation = new Generated(
      id,
      request.title(),
      now.toString(),
      template.id(),
      template.version(),
      request.mode(),
      document.runId(),
      request.title().replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_") + ".ods",
      document.status()
    );
    Files.write(folder.resolve("report.ods"), output, StandardOpenOption.CREATE_NEW);
    json
      .writerWithDefaultPrettyPrinter()
      .writeValue(folder.resolve("snapshot.json").toFile(), document);
    // manifest를 마지막에 저장한 문서만 이력에 표시합니다.
    json
      .writerWithDefaultPrettyPrinter()
      .writeValue(folder.resolve("manifest.json").toFile(), generation);
    return new Result(generation, document);
  }

  public List<Generated> history() throws IOException {
    var out = new ArrayList<Generated>();
    if (Files.isDirectory(root)) try (var folders = Files.list(root)) {
      for (var path : folders.filter(Files::isDirectory).toList()) {
        if (!path.getFileName().toString().matches("[a-f0-9-]{36}")) continue;
        try {
          out.add(json.readValue(path.resolve("manifest.json").toFile(), Generated.class));
        } catch (IOException ignored) {}
      }
    }
    return out
      .stream()
      .sorted(Comparator.comparing(Generated::createdAt).reversed())
      .limit(100)
      .toList();
  }

  public Result get(String id) throws IOException {
    DocumentTemplates.check(id);
    Path folder = root.resolve(id);
    if (!Files.isRegularFile(folder.resolve("manifest.json"))) throw new IllegalArgumentException(
      "생성 문서를 찾을 수 없습니다."
    );
    return new Result(
      json.readValue(folder.resolve("manifest.json").toFile(), Generated.class),
      json.readValue(folder.resolve("snapshot.json").toFile(), DocumentModel.class)
    );
  }

  public byte[] download(String id) throws IOException {
    get(id);
    return Files.readAllBytes(root.resolve(id).resolve("report.ods"));
  }

  public byte[] image(String id, String evidenceId) throws IOException {
    var model = get(id).document();
    // 원본 증적은 생성 폴더의 ODS 내부에 보관합니다. 실행 폴더를 지워도 생성 문서 미리보기가 유지됩니다.
    if (
      model
        .evidence()
        .stream()
        .noneMatch(e -> e.id().equals(evidenceId))
    ) throw new IllegalArgumentException("증적을 찾을 수 없습니다.");
    try (
      var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(download(id)))
    ) {
      for (java.util.zip.ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
        if (
          entry.getName().equals("Pictures/generated-" + evidenceId + ".png")
        ) return zip.readAllBytes();
      }
    }
    throw new IllegalArgumentException("증적 이미지를 찾을 수 없습니다.");
  }
}
