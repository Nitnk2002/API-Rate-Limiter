package com.nit.APIRateLimiter.scheduler;

import com.nit.APIRateLimiter.entity.Project;
import com.nit.APIRateLimiter.repository.ProjectRepository;
import com.nit.APIRateLimiter.service.AlertService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Component
public class AlertEvaluationScheduler {

    private final ProjectRepository projectRepository;
    private final AlertService alertService;

    public AlertEvaluationScheduler(ProjectRepository projectRepository, AlertService alertService) {
        this.projectRepository = projectRepository;
        this.alertService = alertService;
    }

    @Scheduled(cron = "0 */5 * * * *") // Every 5 minutes
    @Transactional(readOnly = true)
    public void evaluateAlerts() {
        log.info("Starting alert evaluation schedule...");
        List<Project> activeProjects = projectRepository.findAll(); // Optimization: only fetch projects with active rules
        
        for (Project project : activeProjects) {
            try {
                if (!project.getIsDeleted()) {
                    alertService.evaluateAlerts(project.getId());
                }
            } catch (Exception e) {
                log.error("Failed to evaluate alerts for project {}", project.getId(), e);
            }
        }
        log.info("Finished alert evaluation.");
    }
}
