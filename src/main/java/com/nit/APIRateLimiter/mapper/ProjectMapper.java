package com.nit.APIRateLimiter.mapper;

import com.nit.APIRateLimiter.dto.response.ProjectResponse;
import com.nit.APIRateLimiter.entity.Project;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ProjectMapper {

    @Mapping(target = "ruleCount", expression = "java(project.getRules() != null ? project.getRules().size() : 0)")
    @Mapping(target = "activeKeyCount", expression = "java(project.getApiKeys() != null ? (int) project.getApiKeys().stream().filter(k -> k.getIsActive()).count() : 0)")
    ProjectResponse toResponse(Project project);
}
