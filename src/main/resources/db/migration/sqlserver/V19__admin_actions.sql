-- Who on the staff changed what, and when: prices, schedules, payments, cancellations, accounts. Rows are only ever added.
CREATE TABLE admin_actions (
 id BIGINT IDENTITY PRIMARY KEY,
 actor_email NVARCHAR(160) NOT NULL,
 area NVARCHAR(20) NOT NULL,
 summary NVARCHAR(500) NOT NULL,
 link NVARCHAR(200) NULL,
 created_at DATETIME2 NOT NULL
);
CREATE INDEX ix_admin_actions_actor ON admin_actions(actor_email, id);
CREATE INDEX ix_admin_actions_area ON admin_actions(area, id);
