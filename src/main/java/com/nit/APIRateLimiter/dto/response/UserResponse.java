package com.nit.APIRateLimiter.dto.response;

import com.nit.APIRateLimiter.enums.Plan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private UUID id;
    private String name;
    private String email;
    private String imageUrl;
    private Plan plan;
    private String companyName;
    private String position;
}
