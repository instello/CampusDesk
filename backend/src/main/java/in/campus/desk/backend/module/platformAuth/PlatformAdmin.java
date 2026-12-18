package in.campus.desk.backend.module.platformAuth;

import in.campus.desk.backend.module.auth.Account;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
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
    @OneToOne(optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private Account account;

    // Existing review and clarification history references this immutable key.
    @Id
    @Column(length = 254)
    private String email;

    @Column(nullable = false)
    private boolean active;

    @Version
    private long version;

    protected PlatformAdmin() {}
}
