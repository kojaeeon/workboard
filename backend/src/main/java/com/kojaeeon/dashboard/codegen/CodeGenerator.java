package com.kojaeeon.dashboard.codegen;

import java.util.List;

/** 샘플 생성기를 교체하기 위한 인터페이스입니다. 생성 결과는 상대 파일 경로·본문·언어를 가진 GeneratedFile 목록으로 반환합니다. */
public interface CodeGenerator {
  record GeneratedFile(String path, String content, String language) {}

  List<GeneratedFile> generate(GenerationRequest request);

  default String status() {
    return "코드 생성 완료";
  }
}
