package com.kojaeeon.dashboard.codegen;

import com.kojaeeon.dashboard.documents.MarkdownSources;
import com.kojaeeon.dashboard.documents.LocalDocumentService;
import java.io.IOException;
import java.util.ArrayList;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 코드 생성 API입니다. MD 자동 입력 → 미리보기 생성 → 생성 ID로 ZIP 다운로드 흐름을 화면에 제공합니다. */
@RestController
@RequestMapping("/api/codegen")
public class CodeGenController {

  private final CodeGenService service;
  private final MarkdownSources sources;

  public CodeGenController(CodeGenService service, MarkdownSources sources) {
    this.service = service;
    this.sources = sources;
  }

  @GetMapping("/sources")
  public MarkdownSources.Listing sources() {
    // 샘플 모드 전용 예시를 맨 앞에 두고 저장 문서·등록 폴더의 MD를 이어 붙입니다.
    var listing = sources.list(true, true, false);
    var items = new ArrayList<MarkdownSources.Source>();
    items.add(
      new MarkdownSources.Source("example:codegen-sample.md", "기본 예시 · 작업 코드 생성", "내장 예시")
    );
    items.addAll(listing.sources());
    return new MarkdownSources.Listing(items, listing.warnings());
  }

  @GetMapping("/inputs")
  public CodeGenService.Inputs inputs(@RequestParam String key) throws IOException {
    // 임의의 클래스패스 경로를 열지 않고 이 화면에 등록한 예시만 허용합니다.
    if ("example:codegen-sample.md".equals(key)) {
      try (var input = new ClassPathResource("examples/codegen-sample.md").getInputStream()) {
        return service.read(LocalDocumentService.decode(input.readAllBytes()));
      }
    }
    return service.read(sources.read(key, true, true, false).content());
  }

  @PostMapping("/preview")
  public CodeGenService.Preview preview(@RequestBody GenerationRequest request) {
    return service.preview(request);
  }

  public record QueryGeneration(String queryId, GenerationRequest request) {}

  @PostMapping("/query-preview")
  public CodeGenService.Preview queryPreview(@RequestBody QueryGeneration input) {
    if (input.request() == null) throw new IllegalArgumentException("생성 정보를 입력하세요.");
    return service.previewFromQuery(input.queryId(), input.request());
  }

  @GetMapping("/previews/{id}/zip")
  public ResponseEntity<byte[]> zip(@PathVariable String id) {
    var preview = service.get(id);
    return ResponseEntity.ok()
      .contentType(MediaType.parseMediaType("application/zip"))
      .header(
        HttpHeaders.CONTENT_DISPOSITION,
        ContentDisposition.attachment().filename(preview.archiveName()).build().toString()
      )
      .body(CodeGenService.buildZip(preview.files()));
  }
}
