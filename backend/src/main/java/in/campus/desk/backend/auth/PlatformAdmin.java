package in.campus.desk.backend.auth;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "platform_admins")
class PlatformAdmin {
    @Id
    @Column(length = 254)
    private String email;

    @Column(nullable = false)
    private boolean active;

    @Version
    private long version;

    protected PlatformAdmin() {}
}
