package com.kojaeeon.dashboard.documentgen;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/** 문서 생성·양식 관리·이력·다운로드 API입니다. 화면 미리보기와 다운로드는 같은 생성 스냅샷을 사용합니다. */
@RestController
@RequestMapping("/api/document-generation")
public class DocumentGenerationController {

  private final DocumentTemplates templates;
  private final DocumentGenerationService service;

  public DocumentGenerationController(
    DocumentTemplates templates,
    DocumentGenerationService service
  ) {
    this.templates = templates;
    this.service = service;
  }

  @GetMapping("/templates")
  public List<DocumentTemplates.Info> templates() throws IOException {
    return templates.list();
  }

  @PostMapping("/templates")
  public DocumentTemplates.Info upload(@RequestParam String title, @RequestParam MultipartFile file)
    throws IOException {
    return templates.upload(title, file.getBytes());
  }

  @GetMapping("/templates/{id}/file")
  public ResponseEntity<byte[]> template(@PathVariable String id) throws IOException {
    return ods(templates.read(id), "template.ods");
  }

  @GetMapping("/generations")
  public List<DocumentGenerationService.Generated> history() throws IOException {
    return service.history();
  }

  @PostMapping("/generations")
  public DocumentGenerationService.Result generate(
    @RequestBody DocumentGenerationService.Request input
  ) throws IOException {
    return service.generate(input);
  }

  @GetMapping("/generations/{id}")
  public DocumentGenerationService.Result get(@PathVariable String id) throws IOException {
    return service.get(id);
  }

  @GetMapping("/generations/{id}/file")
  public ResponseEntity<byte[]> download(@PathVariable String id) throws IOException {
    return ods(service.download(id), service.get(id).generation().fileName());
  }

  @GetMapping("/generations/{id}/evidence/{evidenceId}")
  public ResponseEntity<byte[]> image(@PathVariable String id, @PathVariable String evidenceId)
    throws IOException {
    return ResponseEntity.ok().contentType(MediaType.IMAGE_PNG).body(service.image(id, evidenceId));
  }

  private ResponseEntity<byte[]> ods(byte[] bytes, String name) {
    return ResponseEntity.ok()
      .contentType(MediaType.parseMediaType(OdsRenderer.MIME))
      .header(
        HttpHeaders.CONTENT_DISPOSITION,
        ContentDisposition.attachment().filename(name, StandardCharsets.UTF_8).build().toString()
      )
      .body(bytes);
  }
}
