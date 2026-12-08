-- Optional VIP appointment request ("Décrivez brièvement votre projet") on the foire reservation form.
-- Idempotent and safe to run before or after deploying the backend:
-- nullable column, no default, existing reservations are untouched.
ALTER TABLE reservations
    ADD COLUMN IF NOT EXISTS vip_project_description TEXT;
