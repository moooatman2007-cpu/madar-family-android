# Student contact channels

Every active link between a Family student and a teacher has one conversation channel.

- The channel is created automatically when the teacher link becomes active.
- Existing active links are backfilled idempotently.
- Creating a channel does not create an opening message or notification.
- A student can see and open the channel before the first message.
- A guardian must explicitly enable student participation before the student can read messages, receive read-state updates, or send messages.
- Parent and linked teacher access remains available through their existing role-scoped messaging RPCs.
- Revoking student consent keeps the channel visible as a contact entry while the student message history remains inaccessible.

The database uniqueness constraint on `(family_student_id, teacher_student_id)` prevents duplicate channels. The student directory RPC derives the student identity from the authenticated, bound student session; clients cannot choose another student's identity.
