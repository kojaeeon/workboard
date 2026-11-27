/** Mermaid 다이어그램을 SVG로 변환합니다. 테마 설정과 렌더링 처리를 문서 미리보기·PDF 출력에서 공유합니다. */
import mermaid from 'mermaid'

let queue: Promise<unknown> = Promise.resolve()
let diagramId = 0

export function renderMermaid(source: string, theme: string) {
  // Mermaid의 전역 테마 설정이 동시에 섞이지 않도록 렌더링을 큐에 넣어 순서대로 처리합니다.
  const result = queue.then(async () => {
    mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: theme as any })
    const output = await mermaid.render(`diagram_${++diagramId}`, source)
    return output.svg
  })
  queue = result.catch(() => {})
  return result
}
