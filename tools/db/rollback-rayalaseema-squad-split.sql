-- ============================================================================
-- Rollback for Rayalaseema squad split (Anantapur / Kurnool -> Rayalaseema)
-- Database: farmer-db-for-ground-ops
--
-- This reverses the master geo split and the 64 active territory-specific
-- SalesArea updates. It does not modify historical attendance/expense/
-- activity/demo records, which were never changed by the forward migration.
-- Pre-change row snapshots are in reports/rayalaseema_split_backup_20261230/.
-- ============================================================================

SET XACT_ABORT ON;
BEGIN TRANSACTION;

DECLARE @Now nvarchar(40) = CONVERT(varchar(19), SYSUTCDATETIME(), 126) + '+0000';

/* Restore active Anantapur territory scopes to RAYALASEEMA */
UPDATE dbo.UserAccessControlMapping
SET SalesArea = JSON_MODIFY(SalesArea, '$[0].L3', 'L30003'),
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE LOWER(ISNULL(IsActive, '')) IN ('1', 'true')
  AND ISJSON(SalesArea) = 1
  AND (SELECT COUNT(*) FROM OPENJSON(SalesArea)) = 1
  AND JSON_VALUE(SalesArea, '$[0].L3') = 'L30018'
  AND JSON_VALUE(SalesArea, '$[0].L4') IN
      ('L400012', 'L400010', 'L400145', 'L400014', 'L400018');

/* Restore active Kurnool territory scopes to RAYALASEEMA */
UPDATE dbo.UserAccessControlMapping
SET SalesArea = JSON_MODIFY(SalesArea, '$[0].L3', 'L30003'),
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE LOWER(ISNULL(IsActive, '')) IN ('1', 'true')
  AND ISJSON(SalesArea) = 1
  AND (SELECT COUNT(*) FROM OPENJSON(SalesArea)) = 1
  AND JSON_VALUE(SalesArea, '$[0].L3') = 'L30019'
  AND JSON_VALUE(SalesArea, '$[0].L4') IN
      ('L400011', 'L400013', 'L400015', 'L400016', 'L400017');

/* Move territories back to RAYALASEEMA */
UPDATE dbo.L4
SET L3Id = 'L30003', L3Name = 'RAYALASEEMA',
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE L3Id IN ('L30018', 'L30019')
  AND L4Id IN ('L400010','L400011','L400012','L400013','L400014',
               'L400015','L400016','L400017','L400018','L400145');

/* Align FOTs back to RAYALASEEMA */
UPDATE l5
SET L3Id = l4.L3Id, L3Name = l4.L3Name,
    UpdatedBy = 'Admin', UpdatedDate = @Now
FROM dbo.L5 l5
JOIN dbo.L4 l4 ON l4.L4Id = l5.L4Id
WHERE l4.L3Id = 'L30003'
  AND (ISNULL(l5.L3Id, '') <> l4.L3Id OR ISNULL(l5.L3Name, '') <> l4.L3Name);

/* Reactivate old squad */
UPDATE dbo.L3
SET IsActive = '1', UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE L3Id = 'L30003';

/* Remove the two newly-created squad rows only after they have no territories. */
DELETE FROM dbo.L3
WHERE L3Id IN ('L30018', 'L30019')
  AND _id IN ('340915842211681346', '340915842211681347')
  AND NOT EXISTS (SELECT 1 FROM dbo.L4 WHERE L3Id IN ('L30018', 'L30019'));

COMMIT TRANSACTION;
PRINT 'Rayalaseema squad split rollback completed.';
