-- SET SQL_SAFE_UPDATES = 0;

-- DELETE FROM huddle.conversation_invitations;
-- DELETE FROM huddle.conversation_participants;
-- DELETE FROM huddle.messages;        -- enlève cette ligne si la table n'existe pas
-- DELETE FROM huddle.conversations;

-- SET SQL_SAFE_UPDATES = 1;

SELECT * FROM huddle.conversation_invitations;
SELECT * FROM huddle.conversation_participants;
SELECT * FROM huddle.conversations;

