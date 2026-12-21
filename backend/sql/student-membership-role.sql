-- Run once on databases created by the earlier student-access branch.
-- Invalid membership links cause the entire upgrade to roll back.
BEGIN;

ALTER TABLE campus_members ADD CONSTRAINT uq_member_campus_role UNIQUE (id, campus_id, role);
ALTER TABLE students
    ADD COLUMN member_role varchar(255) DEFAULT 'STUDENT' NOT NULL CHECK (member_role = 'STUDENT'),
    ADD CONSTRAINT fk_student_membership FOREIGN KEY (member_id, campus_id, member_role)
        REFERENCES campus_members (id, campus_id, role);

COMMIT;
