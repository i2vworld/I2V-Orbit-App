-- ============================================================================
-- Split RAYALASEEMA squad into Anantapur and Kurnool squads
-- Database : farmer-db-for-ground-ops (Azure SQL)
-- Tables   : dbo.L3 (squads), dbo.L4 (territories), dbo.L5 (FOTs),
--            dbo.UserAccessControlMapping (active territory sales-area scopes)
--
-- Safe/transactional/idempotent: duplicate guards, no deletes, no schema
-- changes, no historical transaction/attendance updates.
-- ============================================================================

SET XACT_ABORT ON;
BEGIN TRANSACTION;

DECLARE @Now nvarchar(40) = CONVERT(varchar(19), SYSUTCDATETIME(), 126) + '+0000';
DECLARE @AnantapurL3Id nvarchar(20) = 'L30018';
DECLARE @KurnoolL3Id nvarchar(20) = 'L30019';
DECLARE @OldL3Id nvarchar(20) = 'L30003';

/* Remove old squad data from active scope only after checking it exists. */
IF NOT EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Id = @OldL3Id AND L3Name = 'RAYALASEEMA')
    THROW 51000, 'RAYALASEEMA squad (L30003) was not found.', 1;

/* Duplicate/conflict guards */
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Id = @AnantapurL3Id AND L3Name <> 'Anantapur')
    THROW 51001, 'L30018 already exists with a different squad name.', 1;
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Id = @KurnoolL3Id AND L3Name <> 'Kurnool')
    THROW 51002, 'L30019 already exists with a different squad name.', 1;
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Name = 'Anantapur' AND L3Id <> @AnantapurL3Id)
    THROW 51003, 'Anantapur squad already exists with another L3Id.', 1;
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Name = 'Kurnool' AND L3Id <> @KurnoolL3Id)
    THROW 51004, 'Kurnool squad already exists with another L3Id.', 1;
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE _id = '340915842211681346' AND L3Id <> @AnantapurL3Id)
    THROW 51005, 'Anantapur _id is already used by another squad.', 1;
IF EXISTS (SELECT 1 FROM dbo.L3 WHERE _id = '340915842211681347' AND L3Id <> @KurnoolL3Id)
    THROW 51006, 'Kurnool _id is already used by another squad.', 1;

/* Create Anantapur squad under the same Unit as Rayalaseema. */
IF NOT EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Id = @AnantapurL3Id)
INSERT INTO dbo.L3
    (_id, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L3ErpCode,
     IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
SELECT
    '340915842211681346',
    L1Id, L1Name, L2Id, L2Name,
    @AnantapurL3Id, 'Anantapur', '',
    '1', TenantId, TenantName, 'Admin', @Now
FROM dbo.L3
WHERE L3Id = @OldL3Id;

/* Create Kurnool squad under the same Unit as Rayalaseema. */
IF NOT EXISTS (SELECT 1 FROM dbo.L3 WHERE L3Id = @KurnoolL3Id)
INSERT INTO dbo.L3
    (_id, L1Id, L1Name, L2Id, L2Name, L3Id, L3Name, L3ErpCode,
     IsActive, TenantId, TenantName, CreatedBy, CreatedDate)
SELECT
    '340915842211681347',
    L1Id, L1Name, L2Id, L2Name,
    @KurnoolL3Id, 'Kurnool', '',
    '1', TenantId, TenantName, 'Admin', @Now
FROM dbo.L3
WHERE L3Id = @OldL3Id;

/* Move the 5 verified Anantapur territories. */
UPDATE dbo.L4
SET L3Id = @AnantapurL3Id, L3Name = 'Anantapur',
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE L3Id = @OldL3Id
  AND L4Id IN ('L400012', 'L400010', 'L400145', 'L400014', 'L400018');

/* Move the 5 verified Kurnool territories. */
UPDATE dbo.L4
SET L3Id = @KurnoolL3Id, L3Name = 'Kurnool',
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE L3Id = @OldL3Id
  AND L4Id IN ('L400011', 'L400013', 'L400015', 'L400016', 'L400017');

/* Keep FOT rows' denormalized squad fields aligned with their territories. */
UPDATE l5
SET L3Id = l4.L3Id, L3Name = l4.L3Name,
    UpdatedBy = 'Admin', UpdatedDate = @Now
FROM dbo.L5 l5
JOIN dbo.L4 l4 ON l4.L4Id = l5.L4Id
WHERE l4.L3Id IN (@AnantapurL3Id, @KurnoolL3Id)
  AND (ISNULL(l5.L3Id, '') <> l4.L3Id OR ISNULL(l5.L3Name, '') <> l4.L3Name);

/* Update active territory-specific SalesArea scopes to the new squad ID.
   Only single-entry active rows with a verified target territory are changed.
   Unresolved L3-only rows and inactive rows are intentionally left unchanged. */
UPDATE dbo.UserAccessControlMapping
SET SalesArea = JSON_MODIFY(SalesArea, '$[0].L3', @AnantapurL3Id),
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE LOWER(ISNULL(IsActive, '')) IN ('1', 'true')
  AND ISJSON(SalesArea) = 1
  AND (SELECT COUNT(*) FROM OPENJSON(SalesArea)) = 1
  AND JSON_VALUE(SalesArea, '$[0].L4') IN
      ('L400012', 'L400010', 'L400145', 'L400014', 'L400018');

UPDATE dbo.UserAccessControlMapping
SET SalesArea = JSON_MODIFY(SalesArea, '$[0].L3', @KurnoolL3Id),
    UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE LOWER(ISNULL(IsActive, '')) IN ('1', 'true')
  AND ISJSON(SalesArea) = 1
  AND (SELECT COUNT(*) FROM OPENJSON(SalesArea)) = 1
  AND JSON_VALUE(SalesArea, '$[0].L4') IN
      ('L400011', 'L400013', 'L400015', 'L400016', 'L400017');

/* Post-move validation */
IF (SELECT COUNT(*) FROM dbo.L4 WHERE L3Id = @AnantapurL3Id) <> 5
    THROW 51010, 'Anantapur does not have exactly 5 territories.', 1;
IF (SELECT COUNT(*) FROM dbo.L4 WHERE L3Id = @KurnoolL3Id) <> 5
    THROW 51011, 'Kurnool does not have exactly 5 territories.', 1;
IF EXISTS (SELECT 1 FROM dbo.L4 WHERE L3Id = @OldL3Id)
    THROW 51012, 'RAYALASEEMA still has territories; aborting deactivation.', 1;
IF EXISTS (
    SELECT 1
    FROM dbo.L5 l5
    JOIN dbo.L4 l4 ON l4.L4Id = l5.L4Id
    WHERE l4.L3Id IN (@AnantapurL3Id, @KurnoolL3Id)
      AND (ISNULL(l5.L3Id, '') <> l4.L3Id OR ISNULL(l5.L3Name, '') <> l4.L3Name)
)
    THROW 51013, 'FOT denormalized squad fields are not aligned.', 1;

/* Retain the old squad row for history/audit and deactivate it. */
UPDATE dbo.L3
SET IsActive = '0', UpdatedBy = 'Admin', UpdatedDate = @Now
WHERE L3Id = @OldL3Id;

COMMIT TRANSACTION;
PRINT 'Rayalaseema squad split applied successfully.';
