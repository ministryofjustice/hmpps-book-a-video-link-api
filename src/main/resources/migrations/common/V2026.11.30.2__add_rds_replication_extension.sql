-- Enable the pglogical extension if it is available and not already created
-- Grant rds_replication to the DPR user
DO $$
BEGIN
  IF EXISTS (SELECT 1 FROM pg_available_extensions WHERE name = 'pglogical') THEN
    CREATE EXTENSION IF NOT EXISTS pglogical;
    GRANT rds_replication to ${dpr_user};
  END IF;
END
$$;
