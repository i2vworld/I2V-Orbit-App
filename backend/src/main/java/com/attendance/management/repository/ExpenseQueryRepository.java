package com.attendance.management.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Read-only access to the legacy expense tables. Dates and amounts are stored
 * as text in this export, so the service normalises them after loading.
 */
@Repository
@Transactional(readOnly = true)
public class ExpenseQueryRepository {

    private final JdbcTemplate jdbc;

    public ExpenseQueryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ClaimRecord> findAllClaims() {
        return jdbc.query("""
                SELECT _id, UserName, FirstName, ExpenseClaimedOn,
                       ExpenseApprovalstatus, L2Name, L3Name, L4Name, ExpenseList,
                       Activity, ActivityValue, GeneralActivityValue, ExpenseRemarks,
                       ApprovalHistory, ActivityDetails, ExpenseType,
                       TotalExpenseAmount, CorrectedTotalExpenseAmount,
                       ExpenseProof1, ExpenseProof2,
                       TotalBillProof1, TotalBillProof2, TotalBillProof3
                FROM dbo.Expense
                WHERE ExpenseClaimedOn IS NOT NULL
                  AND LTRIM(RTRIM(ExpenseClaimedOn)) <> ''
                """, (result, rowNum) -> new ClaimRecord(
                result.getString("_id"),
                result.getString("UserName"),
                result.getString("FirstName"),
                result.getString("ExpenseClaimedOn"),
                result.getInt("ExpenseApprovalstatus"),
                result.getString("L2Name"),
                result.getString("L3Name"),
                result.getString("L4Name"),
                result.getString("ExpenseList"),
                result.getString("Activity"),
                result.getString("ActivityValue"),
                result.getString("GeneralActivityValue"),
                result.getString("ExpenseRemarks"),
                result.getString("ApprovalHistory"),
                result.getString("ActivityDetails"),
                result.getString("ExpenseType"),
                result.getString("TotalExpenseAmount"),
                result.getString("CorrectedTotalExpenseAmount"),
                result.getString("ExpenseProof1"),
                result.getString("ExpenseProof2"),
                result.getString("TotalBillProof1"),
                result.getString("TotalBillProof2"),
                result.getString("TotalBillProof3")));
    }

    public List<SpendRecord> findAllSpendRows() {
        return jdbc.query("""
                SELECT ExpenseDate, Month, [Year], Category, Segment, L2Name, L3Name, L4Name,
                       L5Name, ProductName, CropName, Vendor, Particular, SplitAmount
                FROM dbo.ExpenseTracker
                WHERE ExpenseDate IS NOT NULL
                  AND LTRIM(RTRIM(ExpenseDate)) <> ''
                """, (result, rowNum) -> new SpendRecord(
                result.getString("ExpenseDate"),
                result.getString("Category"),
                result.getString("Segment"),
                result.getString("L2Name"),
                result.getString("L3Name"),
                result.getString("L4Name"),
                result.getString("L5Name"),
                result.getString("ProductName"),
                result.getString("CropName"),
                result.getString("Vendor"),
                result.getString("SplitAmount"),
                result.getString("Particular"),
                result.getString("Month"),
                result.getString("Year")));
    }

    public List<WalletTransactionRecord> findAllWalletTransactions() {
        return jdbc.query("""
                SELECT _id, EmployeeId, EmployeeName, EmployeePhone, TxnTimestamp,
                       Amount, Currency, TxnType, Activity, Product, CROP,
                       [Expense Types], [Squad Name], [Territory name], FOT,
                       MerchantName, MerchantUpiId, LocationName, AttachmentUrls,
                       Remarks, TxnId, SplitStatus, CustomFields, L2Name, L3Name, L4Name
                FROM dbo.WalletTransactions
                WHERE TxnTimestamp IS NOT NULL
                  AND LTRIM(RTRIM(TxnTimestamp)) <> ''
                """, (result, rowNum) -> new WalletTransactionRecord(
                result.getString("_id"),
                result.getString("EmployeeId"),
                result.getString("EmployeeName"),
                result.getString("EmployeePhone"),
                result.getString("TxnTimestamp"),
                result.getString("Amount"),
                result.getString("Currency"),
                result.getString("TxnType"),
                result.getString("Activity"),
                result.getString("Product"),
                result.getString("CROP"),
                result.getString("Expense Types"),
                result.getString("Squad Name"),
                result.getString("Territory name"),
                result.getString("FOT"),
                result.getString("MerchantName"),
                result.getString("MerchantUpiId"),
                result.getString("LocationName"),
                result.getString("AttachmentUrls"),
                result.getString("Remarks"),
                result.getString("TxnId"),
                result.getInt("SplitStatus"),
                result.getString("CustomFields"),
                result.getString("L2Name"),
                result.getString("L3Name"),
                result.getString("L4Name")));
    }

    public List<FundingRecord> findAllWalletFunding() {
        return jdbc.query("""
                SELECT EmployeeId, EmployeeName, EmployeePhone, TxnTimestamp,
                       Amount, EventType, TxnId, RoleName, L2Name, L3Name, L4Name, L5Name
                FROM dbo.VirtualAccountTransactions
                WHERE TxnTimestamp IS NOT NULL
                  AND LTRIM(RTRIM(TxnTimestamp)) <> ''
                  AND EventType IN (
                      'virtual_account.transfer.out',
                      'virtual_account.transfer.in')
                """, (result, rowNum) -> new FundingRecord(
                result.getString("EmployeeId"),
                result.getString("EmployeeName"),
                result.getString("EmployeePhone"),
                result.getString("TxnTimestamp"),
                result.getString("Amount"),
                result.getString("EventType"),
                result.getString("TxnId"),
                result.getString("RoleName"),
                result.getString("L2Name"),
                result.getString("L3Name"),
                result.getString("L4Name"),
                result.getString("L5Name")));
    }

    /** Wallet transaction ids that already have an activity mapping. */
    public List<String> findMappedWalletTransactions() {
        return jdbc.queryForList("""
                SELECT DISTINCT WalletTxnId
                FROM dbo.ActivityWalletMapping
                WHERE WalletTxnId IS NOT NULL
                  AND LTRIM(RTRIM(WalletTxnId)) <> ''
                """, String.class);
    }

    public List<AdvanceRecord> findAllAdvances() {
        return jdbc.query("""
                SELECT UserName, FirstName, Date, Amount, Type, RoleName,
                       L2Name, L3Name, L4Name, L5Name
                FROM dbo.Advances
                WHERE Date IS NOT NULL AND LTRIM(RTRIM(Date)) <> ''
                """, (result, rowNum) -> new AdvanceRecord(
                result.getString("UserName"),
                result.getString("FirstName"),
                result.getString("Date"),
                result.getString("Amount"),
                result.getString("Type"),
                result.getString("RoleName"),
                result.getString("L2Name"),
                result.getString("L3Name"),
                result.getString("L4Name"),
                result.getString("L5Name")));
    }

    public List<UserRoleRecord> findUserRoles() {
        return jdbc.query("""
                SELECT UserName, RoleName
                FROM dbo.UserDetails
                WHERE UserName IS NOT NULL AND LTRIM(RTRIM(UserName)) <> ''
                """, (result, rowNum) -> new UserRoleRecord(
                result.getString("UserName"),
                result.getString("RoleName")));
    }

    public record ClaimRecord(
            String id,
            String userId,
            String firstName,
            String claimedOn,
            int status,
            String l2Name,
            String l3Name,
            String l4Name,
            String expenseList,
            String activity,
            String activityValue,
            String generalActivityValue,
            String remarks,
            String approvalHistory,
            String activityDetails,
            String expenseType,
            String totalAmount,
            String correctedAmount,
            String expenseProof1,
            String expenseProof2,
            String totalBillProof1,
            String totalBillProof2,
            String totalBillProof3) {

        public ClaimRecord(
                String id,
                String userId,
                String firstName,
                String claimedOn,
                int status,
                String l2Name,
                String l3Name,
                String l4Name,
                String expenseList) {
            this(id, userId, firstName, claimedOn, status, l2Name, l3Name,
                    l4Name, expenseList, null, null, null, null,
                    null, null, null, null, null,
                    null, null, null, null, null);
        }

        public ClaimRecord(
                String id,
                String userId,
                String firstName,
                String claimedOn,
                int status,
                String l2Name,
                String l3Name,
                String l4Name,
                String expenseList,
                String activity,
                String activityValue,
                String generalActivityValue,
                String remarks) {
            this(id, userId, firstName, claimedOn, status, l2Name, l3Name,
                    l4Name, expenseList, activity, activityValue,
                    generalActivityValue, remarks, null, null, null, null, null,
                    null, null, null, null, null);
        }
    }

    public record SpendRecord(
            String expenseDate,
            String category,
            String segment,
            String l2Name,
            String l3Name,
            String l4Name,
            String l5Name,
            String productName,
            String cropName,
            String vendor,
            String amountText,
            String particular,
            String month,
            String year) {

        public SpendRecord(
                String expenseDate,
                String category,
                String segment,
                String l2Name,
                String l3Name,
                String l4Name,
                String l5Name,
                String productName,
                String cropName,
                String vendor,
                String amountText,
                String particular) {
            this(expenseDate, category, segment, l2Name, l3Name, l4Name, l5Name,
                    productName, cropName, vendor, amountText, particular, null, null);
        }

        public SpendRecord(
                String expenseDate,
                String category,
                String segment,
                String l2Name,
                String l3Name,
                String l4Name,
                String l5Name,
                String productName,
                String cropName,
                String vendor,
                String amountText) {
            this(expenseDate, category, segment, l2Name, l3Name, l4Name,
                    l5Name, productName, cropName, vendor, amountText, null, null, null);
        }
    }

    public record WalletTransactionRecord(
            String id,
            String employeeId,
            String employeeName,
            String employeePhone,
            String timestamp,
            String amountText,
            String currency,
            String transactionType,
            String activity,
            String product,
            String crop,
            String expenseType,
            String squad,
            String territory,
            String fot,
            String merchantName,
            String merchantUpi,
            String location,
            String attachments,
            String remarks,
            String transactionId,
            int splitStatus,
            String customFields,
            String unit,
            String squadGeo,
            String territoryGeo) {
    }

    public record FundingRecord(
            String employeeId,
            String employeeName,
            String employeePhone,
            String timestamp,
            String amountText,
            String eventType,
            String transactionId,
            String role,
            String unit,
            String squad,
            String territory,
            String fot) {
    }

    public record AdvanceRecord(
            String employeeId,
            String employeeName,
            String date,
            String amountText,
            String type,
            String role,
            String unit,
            String squad,
            String territory,
            String fot) {
    }

    public record UserRoleRecord(String userId, String roleName) {
    }
}

