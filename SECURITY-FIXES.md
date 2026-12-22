# Security fixes

| # | Severity | Problem | Fix |
|---|----------|---------|-----|
| 1 | Critical | Public `/register-user` bound the whole `User` object: anyone could POST `role=ADMIN` (instant admin) or an existing `id` (overwrite another account). | Only name/email/phone/password are copied; role must be STUDENT or OWNER; new row always; email + password (8-72 chars) validated. |
| 2 | Critical | `{ownerId}` in owner URLs was never compared with the logged-in user: any owner could view, add, edit, toggle, delete or bookings-list another owner's data. Delete didn't even check the listing's owner. | New `AccessGuard`; every owner endpoint now requires the caller to be that owner and the listing to be theirs. |
| 3 | Critical | Admin edit/update routes were exempt from CSRF, so any website could change a user's role/password via an admin's browser. | CSRF exemption removed. |
| 4 | High | State-changing GET links (delete property, delete user): triggerable by any `<img>` tag. | Now POST forms with confirm dialogs. |
| 5 | High | Property add bound `id`/`owner`/`imageUrls` from the request (overwrite or take over another listing). | Fields disallowed in the binder; id forced to null on create; ranges/lengths validated. |
| 6 | High | Stored XSS: property titles were put into map popup/tooltip HTML unescaped (search.html). | Titles are HTML-escaped. |
| 7 | High | `/profile/{id}` showed any user's email, phone and listings to any logged-in user. | Self or admin only. |
| 8 | Medium | Image upload accepted any file type; delete-image called Cloudinary for arbitrary URLs. | Type, size, count and file-signature checks; Cloudinary delete only for images that belong to the listing. |
| 9 | Medium | No brute-force protection on login. | 5 failures / 15 min per IP+email, then temporarily blocked. |
| 10 | Medium | Error page leaked exception class names/messages. | Generic message to users, details only in server log; Spring error output hardened. |
| 11 | Low | Booking: unparsable/past dates caused a 500; unavailable listings could be booked via direct POST. | Validated. |
| 12 | Low | Session cookie flags, CSP/Referrer-Policy headers, `/student/**` role rule, explicit auth on booking routes, `env` file not git-ignored. | Added (set `COOKIE_SECURE=true` in production). |

## Do these yourself
* The zip you shared contained a real `.env` / `env` (database + Cloudinary + admin credentials). They are not in git, but if the zip was shared or uploaded anywhere, rotate: DB password, Cloudinary API secret, admin password.
* Add Subresource Integrity (`integrity=` + `crossorigin`) to the CDN `<link>`/`<script>` tags, and consider a stricter Content-Security-Policy once inline scripts are moved out.
* `spring.jpa.hibernate.ddl-auto=update` is convenient but risky in production; prefer Flyway/Liquibase.
