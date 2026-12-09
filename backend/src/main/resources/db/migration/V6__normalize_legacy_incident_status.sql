-- Avant V5, une insertion sans statut recevait PENDING au lieu de REPORTED.
UPDATE incident
SET status = 'REPORTED'
WHERE status = 'PENDING' AND NOT author_verified;
