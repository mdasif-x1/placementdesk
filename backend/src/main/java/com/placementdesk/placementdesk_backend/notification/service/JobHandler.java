package com.placementdesk.placementdesk_backend.notification.service;

import com.placementdesk.placementdesk_backend.notification.entity.JobQueue;

public interface JobHandler {

    String getJobType();

    void handle(JobQueue job) throws Exception;
}
