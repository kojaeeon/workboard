package com.kojaeeon.dashboard.documentgen;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/** 내장 양식과 사용자가 수정한 ODS를 불변 버전으로 관리합니다. 등록 시 이름 범위와 ZIP/XML 구조를 검증합니다. */
@Service
public class DocumentTemplates {

  public record Info(String id, String title, String version, String createdAt, boolean builtIn) {}

  private final Path root;
  private final ObjectMapper json;
  private final OdsRenderer renderer;

  public DocumentTemplates(
    @Value("${DASHBOARD_DOCUMENT_PATH:data/generated_documents}") String root,
    ObjectMapper json,
    OdsRenderer renderer
  ) {
    this.root = Path.of(root).toAbsolutePath().normalize().resolve("templates");
    this.json = json;
    this.renderer = renderer;
  }

  public List<Info> list() throws IOException {
    var result = new ArrayList<Info>();
    result.add(info("builtin"));
    if (Files.isDirectory(root)) try (var files = Files.list(root)) {
      for (var path : files
        .filter(p -> p.getFileName().toString().matches("[a-f0-9-]{36}\\.json"))
        .sorted()
        .toList()) {
        try {
          result.add(json.readValue(path.toFile(), Info.class));
        } catch (IOException ignored) {}
      }
    }
    return List.copyOf(result);
  }

  public Info info(String id) throws IOException {
    if ("builtin".equals(id)) return new Info(id, "UI 테스트 보고서 기본 양식", "1", "", true);
    check(id);
    if (!Files.isRegularFile(root.resolve(id + ".json"))) throw new IllegalArgumentException(
      "양식을 찾을 수 없습니다."
    );
    return json.readValue(root.resolve(id + ".json").toFile(), Info.class);
  }

  public byte[] read(String id) throws IOException {
    info(id);
    if ("builtin".equals(id)) try (
      var input = new ClassPathResource("documentgen/ui-test-template.ods").getInputStream()
    ) {
      return input.readAllBytes();
    }
    return Files.readAllBytes(root.resolve(id + ".ods"));
  }

  public synchronized Info upload(String title, byte[] content) throws IOException {
    title = Objects.requireNonNullElse(title, "").strip();
    if (title.isBlank() || title.length() > 100) throw new IllegalArgumentException(
      "양식 이름은 1~100자로 입력하세요."
    );
    renderer.validate(content);
    Files.createDirectories(root);
    String id = UUID.randomUUID().toString();
    var result = new Info(id, title, id.substring(0, 8), Instant.now().toString(), false);
    Files.write(root.resolve(id + ".ods"), content, StandardOpenOption.CREATE_NEW);
    json.writerWithDefaultPrettyPrinter().writeValue(root.resolve(id + ".json").toFile(), result);
    return result;
  }

  static void check(String id) {
    if (
      id == null || !id.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}")
    ) throw new IllegalArgumentException("문서·양식 ID를 확인하세요.");
  }
}
