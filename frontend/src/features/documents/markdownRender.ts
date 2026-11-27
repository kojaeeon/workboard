/** Markdown과 코드를 HTML로 렌더링합니다. 화면에 넣을 HTML은 정리하고 코드에는 언어별 구문 강조를 적용합니다. */
import DOMPurify from 'dompurify'
import hljs from 'highlight.js'
import MarkdownIt from 'markdown-it'

const markdown = new MarkdownIt({ html: true, linkify: true, breaks: false })

export function renderMarkdown(source: string) {
  return DOMPurify.sanitize(markdown.render(source))
}

export function renderCode(source: string, language?: string) {
  return language && hljs.getLanguage(language)
    ? hljs.highlight(source, { language }).value
    : markdown.utils.escapeHtml(source)
}
