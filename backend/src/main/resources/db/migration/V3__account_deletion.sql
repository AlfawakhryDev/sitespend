-- Deleted accounts are anonymised, not removed: their past expenses and approvals stay on the company's books.
ALTER TABLE users ADD COLUMN deleted_at TIMESTAMP WITH TIME ZONE;
