# Student contact channels

Every active link between a Family student and a teacher has one conversation channel.

- The channel is created automatically when the teacher link becomes active.
- Existing active links are backfilled idempotently.
- Creating a channel does not create an opening message or notification.
- A student can see and open the channel before the first message.
- Redeeming a valid teacher invitation code activates the verified student-teacher link and immediately enables the separate student channel; no parent or teacher approval is requested.
- Parent and linked teacher access remains available through their existing role-scoped messaging RPCs.
- Identity is always derived from the authenticated, bound student account. Explicit safety blocks or an inactive/revoked teacher link can still make the channel unavailable.

The database uniqueness constraint on `(family_student_id, teacher_student_id)` prevents duplicate channels. The student directory RPC derives the student identity from the authenticated, bound student session; clients cannot choose another student's identity.


## Separate parent and student conversations

Each active teacher/student link has two channels with different thread IDs: `PARENT` and `STUDENT`. Parent sessions list only parent threads, while student sessions list only student threads. The teacher inbox can access both and labels the intended recipient. Existing guardian history stays in the parent channel; the student channel starts empty, and no placeholder message is sent. As soon as the student redeems the teacher's invitation code and the link is active, the student can read and send messages without waiting for approval. Explicit safety blocks remain enforced.

Migration: `20261217183442_madar_separate_parent_student_chat_channels.sql`.
