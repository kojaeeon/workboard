<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN" "https://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="${package}.${service}Mapper">
    <!-- DB 컬럼명과 Java 속성명을 연결합니다. id 요소는 PK 컬럼입니다. -->
    <resultMap id="resultMap" type="${package}.${service}VO">
<#list columns as column>
        <#if column.primary><id<#else><result</#if> column="${column.name}" property="${column.property}" jdbcType="${column.jdbcType}"/>
</#list>
    </resultMap>

    <select id="findAll" resultMap="resultMap">
        SELECT ${selectColumns} FROM ${table}
    </select>
<#if keys?size gt 0>

    <!-- PK 조건으로 대상을 제한합니다. 복합키는 모든 PK를 AND로 연결합니다. -->
    <select id="findById" resultMap="resultMap">
        SELECT ${selectColumns} FROM ${table}
        WHERE <#list keys as key>${key.quoted} = #{${key.property},jdbcType=${key.jdbcType}}<#sep> AND </#list>
    </select>

    <delete id="delete">
        DELETE FROM ${table}
        WHERE <#list keys as key>${key.quoted} = #{${key.property},jdbcType=${key.jdbcType}}<#sep> AND </#list>
    </delete>
</#if>
<#if insertable?size gt 0>

    <!-- DB가 생성하는 컬럼은 제외합니다. 전달 값이 null이어도 해당 컬럼의 기본값을 자동 적용하지는 않습니다. -->
    <insert id="insert" parameterType="${package}.${service}VO">
        INSERT INTO ${table} (<#list insertable as column>${column.quoted}<#sep>, </#list>)
        VALUES (<#list insertable as column>#{${column.property},jdbcType=${column.jdbcType}}<#sep>, </#list>)
    </insert>
</#if>
<#if keys?size gt 0 && updatable?size gt 0>

    <!-- PK와 생성 컬럼은 변경하지 않습니다. 나머지 컬럼은 전달한 값 전체로 갱신합니다. -->
    <update id="update" parameterType="${package}.${service}VO">
        UPDATE ${table}
        SET <#list updatable as column>${column.quoted} = #{${column.property},jdbcType=${column.jdbcType}}<#sep>, </#list>
        WHERE <#list keys as key>${key.quoted} = #{${key.property},jdbcType=${key.jdbcType}}<#sep> AND </#list>
    </update>
</#if>
</mapper>
