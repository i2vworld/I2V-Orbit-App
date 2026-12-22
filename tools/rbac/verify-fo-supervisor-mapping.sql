-- Verify the FO -> Supervisor mapping after running
-- tools/rbac/apply-fo-supervisor-mapping.sql.
--
-- Read-only: safe to run as the application user.

SET NOCOUNT ON;

-- 1. Active Field Officers with a supervisor value.
SELECT COUNT(*) AS active_fos_with_supervisor
FROM dbo.UserDetails
WHERE IsActive IN ('1', 'true', 'yes')
  AND RoleName = 'Field Officer'
  AND NULLIF(LTRIM(RTRIM(SupervisorId)), '') IS NOT NULL;

-- 2. Supervisors and the number of active FOs tagged to them.
--    Handles comma-separated SupervisorId values.
SELECT
    s.UserName AS supervisor_id,
    s.FirstName + ' ' + s.LastName AS supervisor_name,
    COUNT(DISTINCT fo.UserName) AS tagged_fos
FROM dbo.UserDetails fo
CROSS APPLY STRING_SPLIT(fo.SupervisorId, ',') split
JOIN dbo.UserDetails s
  ON LTRIM(RTRIM(split.value)) = s.UserName
WHERE fo.IsActive IN ('1', 'true', 'yes')
  AND fo.RoleName = 'Field Officer'
  AND s.IsActive IN ('1', 'true', 'yes')
  AND s.RoleName = 'Supervisor'
GROUP BY s.UserName, s.FirstName, s.LastName
ORDER BY tagged_fos DESC, s.UserName;

-- 3. Active FOs mapped to a supervisor that is missing, inactive, or not a
--    Supervisor. These FOs will stay self-only until the supervisor record is
--    fixed.
SELECT
    fo.UserName AS fo_id,
    fo.FirstName + ' ' + fo.LastName AS fo_name,
    LTRIM(RTRIM(split.value)) AS supervisor_id,
    CASE
        WHEN s.UserName IS NULL THEN 'missing'
        WHEN s.IsActive NOT IN ('1', 'true', 'yes') THEN 'inactive'
        ELSE s.RoleName
    END AS supervisor_problem
FROM dbo.UserDetails fo
CROSS APPLY STRING_SPLIT(fo.SupervisorId, ',') split
LEFT JOIN dbo.UserDetails s
  ON LTRIM(RTRIM(split.value)) = s.UserName
WHERE fo.IsActive IN ('1', 'true', 'yes')
  AND fo.RoleName = 'Field Officer'
  AND NULLIF(LTRIM(RTRIM(fo.SupervisorId)), '') IS NOT NULL
  AND (
      s.UserName IS NULL
      OR s.IsActive NOT IN ('1', 'true', 'yes')
      OR s.RoleName <> 'Supervisor'
  )
ORDER BY fo.UserName;

-- 4. FOs with more than one supervisor.
SELECT
    fo.UserName AS fo_id,
    fo.FirstName + ' ' + fo.LastName AS fo_name,
    fo.SupervisorId,
    fo.SupervisorName
FROM dbo.UserDetails fo
WHERE fo.IsActive IN ('1', 'true', 'yes')
  AND fo.RoleName = 'Field Officer'
  AND fo.SupervisorId LIKE '%,%'
ORDER BY fo.UserName;

-- 5. Current backup row count (after the import script has run).
IF OBJECT_ID('dbo.UserDetails_SupervisorBackup_20261208', 'U') IS NOT NULL
BEGIN
    SELECT COUNT(*) AS backup_rows
    FROM dbo.UserDetails_SupervisorBackup_20261208;
END;
