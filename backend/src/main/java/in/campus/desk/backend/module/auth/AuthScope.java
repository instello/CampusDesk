package in.campus.desk.backend.module.auth;

public enum AuthScope {
    PLATFORM("platform-auth", "platform-admin", "adminVersion"),
    WORKSPACE("workspace-auth", "member", "version"),
    CAMPUS_SETUP("campus-setup-auth", "campus-setup", "version");

    final String prefix;
    final String sessions;
    final String versionField;

    AuthScope(String namespace, String name, String versionField) {
        // Redis transactions require all keys in a scope to share a hash slot.
        this.prefix = "campusdesk:{" + namespace + "}:";
        this.sessions = prefix + name + ":sessions:";
        this.versionField = versionField;
    }
}
