-- Give the invited reviewer the Viewer role on the platform owner's project (PLAN AP4, activepieces/README.md).
-- The Community Edition enforces project roles from project_member but has no UI to add a member. Idempotent:
-- a rerun prints INSERT 0 0. Undo: Platform Admin → Users → the reviewer → Delete User (the row goes with it).
--   deploy/dc.sh activepieces exec -T postgres sh -c 'psql -X -U "$POSTGRES_USER" -d "$POSTGRES_DB"' \
--     < deploy/activepieces/reviewer-viewer.sql
\set ON_ERROR_STOP on
insert into project_member (id, "projectId", "platformId", "userId", "projectRoleId")
select substr(md5(random()::text), 1, 21), p.id, p."platformId", u.id, r.id
from platform pl
join project p on p."platformId" = pl.id and p."ownerId" = pl."ownerId" and p.deleted is null
join "user" u on u."platformId" = pl.id and u."platformRole" = 'MEMBER'
join user_identity i on i.id = u."identityId" and i.email = 'activepieces-reviewer@welcome-aboard.example'
join project_role r on r.name = 'Viewer' and r.type = 'DEFAULT' and r."platformId" is null
on conflict ("projectId", "userId", "platformId") do nothing;
