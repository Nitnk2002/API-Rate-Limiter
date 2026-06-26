package com.nit.APIRateLimiter.mapper;

import com.nit.APIRateLimiter.dto.response.RuleResponse;
import com.nit.APIRateLimiter.entity.RateLimitRule;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface RuleMapper {
    RuleResponse toResponse(RateLimitRule rule);
}
