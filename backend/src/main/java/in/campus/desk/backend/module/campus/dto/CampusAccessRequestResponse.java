package in.campus.desk.backend.module.campus.dto;

import in.campus.desk.backend.module.campus.entity.CampusAccessRequest;

import java.util.UUID;

public record CampusAccessRequestResponse(UUID id, CampusAccessRequest.Status status) {}
