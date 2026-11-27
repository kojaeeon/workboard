package ${package};

import java.util.List;
import org.springframework.web.bind.annotation.*;
<#list imports as type>
import ${type};
</#list>

/** ${description} API입니다. HTTP 입력을 받아 Service에 업무 처리를 요청합니다. */
@RestController
@RequestMapping("/api/${endpoint}")
public class ${service}Controller {
    private final ${service}Service service;

    public ${service}Controller(${service}Service service) {
        this.service = service;
    }

    // 전체 목록을 조회합니다. 필요한 페이징·검색 조건은 대상 업무에 맞게 추가하세요.
    @GetMapping
    public List<${service}VO> findAll() { return service.findAll(); }
<#if keys?size gt 0>

    // PK가 있을 때만 단건 조회와 삭제 기능을 생성합니다.
    @GetMapping("${keyPath}")
    public ${service}VO findById(<#list keys as key>@PathVariable("${key.property}") ${key.javaType} ${key.property}<#sep>, </#list>) {
        return service.findById(${keyNames});
    }

    @DeleteMapping("${keyPath}")
    public int delete(<#list keys as key>@PathVariable("${key.property}") ${key.javaType} ${key.property}<#sep>, </#list>) {
        return service.delete(${keyNames});
    }
</#if>
<#if insertable?size gt 0>

    @PostMapping
    public int insert(@RequestBody ${service}VO value) { return service.insert(value); }
</#if>
<#if keys?size gt 0 && updatable?size gt 0>

    @PutMapping("${keyPath}")
    public int update(<#list keys as key>@PathVariable("${key.property}") ${key.javaType} ${key.property}<#sep>, </#list>, @RequestBody ${service}VO value) {
        // URL의 PK를 기준으로 수정 대상을 정합니다. 본문의 PK 값보다 우선합니다.
<#list keys as key>
        value.set${key.suffix}(${key.property});
</#list>
        return service.update(value);
    }
</#if>
}
