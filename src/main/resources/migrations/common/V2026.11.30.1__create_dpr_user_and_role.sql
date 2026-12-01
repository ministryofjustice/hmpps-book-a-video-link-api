-- Create a READ-ONLY group
CREATE ROLE bvls_ro_group;

-- Grant access to existing tables for the read-only group
GRANT USAGE ON SCHEMA public TO bvls_ro_group;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO bvls_ro_group;
GRANT SELECT ON ALL SEQUENCES IN SCHEMA public TO bvls_ro_group;

-- Grant access to future tables to this read-only group
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO bvls_ro_group;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON SEQUENCES TO bvls_ro_group;

-- Create the digital_prison_reporting user within this group
CREATE ROLE ${dpr_user} WITH LOGIN PASSWORD '${dpr_password}' IN GROUP bvls_ro_group;
