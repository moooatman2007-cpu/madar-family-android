-- Keep direct reaction-table writes disabled for authenticated clients.
-- Reactions must flow through toggle_family_message_reaction(), which checks
-- the current user's participation in the message thread.
REVOKE INSERT, UPDATE, DELETE, TRUNCATE, REFERENCES, TRIGGER
ON TABLE public.family_message_reactions
FROM authenticated, PUBLIC, anon;

GRANT SELECT ON TABLE public.family_message_reactions TO authenticated;
