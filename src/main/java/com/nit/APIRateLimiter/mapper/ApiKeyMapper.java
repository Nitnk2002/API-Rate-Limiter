package com.nit.APIRateLimiter.mapper;

import com.nit.APIRateLimiter.dto.response.ApiKeyResponse;
import com.nit.APIRateLimiter.entity.ApiKey;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface ApiKeyMapper {

    @Mapping(target = "maskedKey", expression = "java(\"sk-\" + apiKey.getKeyPrefix() + \"***\")")
    ApiKeyResponse toResponse(ApiKey apiKey);
}
