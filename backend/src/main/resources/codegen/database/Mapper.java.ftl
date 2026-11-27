package ${package};

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
<#list imports as type>
import ${type};
</#list>

/** ${description} SQL 호출 인터페이스입니다. 메서드명은 Mapper XML의 SQL id와 일치해야 합니다. */
@Mapper
public interface ${service}Mapper {
    List<${service}VO> findAll();
<#if keys?size gt 0>
    ${service}VO findById(<#list keys as key>@Param("${key.property}") ${key.javaType} ${key.property}<#sep>, </#list>);
    int delete(<#list keys as key>@Param("${key.property}") ${key.javaType} ${key.property}<#sep>, </#list>);
</#if>
<#if insertable?size gt 0>
    int insert(${service}VO value);
</#if>
<#if keys?size gt 0 && updatable?size gt 0>
    int update(${service}VO value);
</#if>
}
