# Student contact channels

Each active teacher/student link owns two independent conversations with separate thread IDs:

- `PARENT`: teacher ↔ linked parent/guardian. Existing parent history stays in this channel.
- `STUDENT`: teacher ↔ the verified student account. This channel starts empty and receives no placeholder message.

## How student access works

1. The teacher gives the student a teacher invitation code.
2. The student signs in to the verified student account and redeems that code.
3. The invitation RPC activates the teacher/student link. The database trigger creates both channels.
4. The student can immediately open the `STUDENT` channel, read its history, and send messages. No parent or teacher approval is requested.

The student identity is always derived from the authenticated, bound student account. The app cannot choose another student's record or open an unrelated teacher's channel. Only active teacher links are listed.

Explicit safety blocks remain effective. A blocked or closed conversation is not made available by redeeming a code again; the relevant safety block must be reviewed and revoked through the authorized safety workflow. Revoked or inactive teacher links also remove student access.

The legacy `allow_student_participation` field is retained for API compatibility. For student channels it now reflects backend availability (valid bound student + active teacher link + no active safety block); it is not a guardian-consent flag. Legacy consent columns remain unused and are not populated with synthetic consent.

Parent and student channels never share message history, read states, or recipient identity.

Migration: `20261217202939_madar_student_chat_no_guardian_approval.sql`.
