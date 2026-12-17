package in.campus.desk.backend.module.campus.service;

import in.campus.desk.backend.module.campus.entity.Campus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
class WorkspaceLinks {
    private final String publicUrl;

    WorkspaceLinks(@Value("${campusdesk.public-url}") String publicUrl) {
        this.publicUrl = publicUrl;
    }

    String forCampus(Campus campus) {
        return UriComponentsBuilder.fromUriString(publicUrl)
                .pathSegment("campuses", campus.getSlug()).build().encode().toUriString();
    }
}
