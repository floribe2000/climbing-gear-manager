# 3. Every club is a synchronisation stream of its own

## Context

Clubs own gear that several users share (`docs/PLAN.md` §4.5). The Android app is already installed on phones and is
not updated at the same time as the server. It shows every item it receives, without looking at the owner. A user can
join a club that already has gear, and leave it again while the phone is offline.

## Decision

- A pull returns the user's own records, as before. The records of a club are only sent to an app that asks for this
  club, and each club has its own cursor on the device.
- Memberships are records of the user and arrive in the user's own stream.

The alternative was one stream for everything, in which the server asks for a complete new pull (`resync`) after each
change of a membership. The server would have to know which memberships a cursor was based on, and it would have to
recognise apps that cannot tell club gear from personal gear.

## Consequences

- Installed apps keep working and never see club gear.
- Joining a club loads only that club. Leaving it removes only its records.
- A synchronisation needs one more request for every club of the user.
- A record cannot change its owner, because it would have to leave one stream and enter another.
