package com.nit.APIRateLimiter.mapper;

import com.nit.APIRateLimiter.dto.response.TimeseriesResponse;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface AnalyticsMapper {
    // Basic mappers if needed for custom objects,
    // Typically timeseries mapping is handled in JPQL or Service layer directly.
}
