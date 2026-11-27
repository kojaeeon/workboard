package com.kojaeeon.dashboard.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.HandlerMapping;

/** 메뉴 URL에 맞는 페이지 정보와 공통 레이아웃을 Thymeleaf에 전달합니다. 실제 화면 동작은 frontend/src/main.ts가 연결합니다. */
@Controller
class WorkspaceController {

  record Page(String id, String label, String icon) {
    public String path() {
      return "/" + id;
    }
  }

  private static final List<Page> PAGES = List.of(
    new Page("documents", "MD 보기", "description"),
    new Page("work", "Work", "task_alt"),
    new Page("schedule", "일정", "calendar_month"),
    new Page("ui-test", "UI 테스트", "science"),
    new Page("codegen", "코드 생성", "code"),
    new Page("document-generation", "문서 생성", "article"),
    new Page("database", "DB 조회", "storage"),
    new Page("mindmap", "마인드맵", "account_tree")
  );

  @GetMapping({
    "/",
    "/documents",
    "/work",
    "/schedule",
    "/ui-test",
    "/codegen",
    "/document-generation",
    "/database",
    "/mindmap",
  })
  String workspace(HttpServletRequest request, Model model) {
    Object route = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
    Page page = PAGES.stream()
      .filter(item -> item.path().equals(route))
      .findFirst()
      .orElseGet(PAGES::getFirst);
    model.addAttribute("pages", PAGES);
    model.addAttribute("page", page);
    return "workspace";
  }
}
