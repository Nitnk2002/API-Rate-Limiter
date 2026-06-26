package com.nit.APIRateLimiter.repository;

import com.nit.APIRateLimiter.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {
    List<Project> findByUserIdAndIsDeletedFalse(UUID userId);
    Optional<Project> findByIdAndUserIdAndIsDeletedFalse(UUID id, UUID userId);
    long countByUserIdAndIsDeletedFalse(UUID userId);
    boolean existsBySlug(String slug);
}
