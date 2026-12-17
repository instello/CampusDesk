package in.campus.desk.backend.module.platformAuth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.*;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@Table(name = "platform_admins")
public class PlatformAdmin {
    @Id
    @Column(length = 254)
    private String email;

    @Column(nullable = false)
    private boolean active;

    @Version
    private long version;

    protected PlatformAdmin() {}
}
