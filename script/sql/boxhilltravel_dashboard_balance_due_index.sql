-- ----------------------------------------------------------------------------
-- #145 follow-up: the dashboard's "balance due soon / overdue" to-do counts
-- (now implemented since #136 shipped) filter holidays_order by status + balance_due_date.
-- This index was not part of the original boxhilltravel_dashboard.sql migration.
-- ----------------------------------------------------------------------------

ALTER TABLE `holidays_order`
    ADD KEY `idx_status_balance_due_date` (`status`, `balance_due_date`);
