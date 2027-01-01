# IroGram 13.6.2 (75069) — test build

Fixes from the 2027-01-01 audit:
- Gift Premium no longer loads forever: `payments.getPremiumGiftCodeOptions`
  (3/6/12 months, IRR + XTR options), `payments.getStarGifts` (empty catalog),
  `payments.getStarsStatus` (internal wallet balance) and
  `payments.checkCanSendGift` (valid failure result) are implemented in the
  bridge whitelist and the worker. Premium purchase checkout itself is not
  implemented yet; the internal `/gift` star flow is unchanged.
- Persian locale asset rebuilt from current `patch/fa.xml` (asserted keys).
- Profile tab counters: single-pass 1:1 joins instead of per-filter EXISTS;
  empty-query search skips the `instr` scan.
- Suspension: `iro.poll` returns `suspensions` for private counterparts,
  `users.getFullUser` returns `{dialog,suspended,blocked,readonly}`, and
  bot/client `sendMessage` rejects suspended recipients. Native
  `restriction_reason` is intentionally not used.
- Background alerts without FCM: server `after` is 15 min (60 min under
  pressure) instead of hours; NotifyJob uses a 15-minute periodic job with
  5-minute flex, reschedules stale jobs, resets `next` on foreground use,
  keeps checking for 30 days, and the alerts count is the real number of
  new messages (capped at 100).

Tests: `native/fixes1362-test.mjs` plus the existing node/python suites pass.
