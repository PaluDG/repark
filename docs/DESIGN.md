# RePark — product and interface notes

## Who the app is for

- **Residents with assigned spaces:** Publish one or more future intervals when they are away, track and remove unbooked intervals.
- **Residents with visitors:** Browse every parking bay's open time, pick a date and duration, reserve and cancel. The resident books for the visitor; visitors do not need their own account.
- **Building administrators:** Invite verified residents through private one-use codes (email ownership verification is a production follow-up); add, edit, archive and assign bays.

## Interaction decisions

- **Browse first:** The parking board prioritizes the label, location, and all available intervals. "Free time" does not mean the entire day is free.
- **Explicit confirmation:** A reservation is not held until the server confirms it; booking conflicts show a friendly message.
- **Fewer questions:** The booking dialog begins with a valid one-hour stay (or shorter if less space is available). Time presets are shortcuts, not constraints.
- **Owner controls:** Availability can't be withdrawn once future active reservations depend on it. Rather than silently cancelling visits, the app explains why the remove action is disabled.
- **Administrator clarity:** Space removal is a soft archive. Ownership reassignment is blocked while future availability exists; the owner must unpublish first.
- **Private membership:** All parking data requires authentication; new accounts require a code the administrator creates.

## Visual system

- **Design direction:** A quiet local noticeboard meets an architectural site plan; avoids glossy gradient-heavy SaaS templates.
- **Palette:** Deep evergreen `#243d30`, off-white `#f7f6f0`, lime paper `#dfe8a1`, sandstone `#f1e7d6`, warm text `#304437`.
- **Imagery:** Custom CSS parking-bay illustrations, not stock photos or remotely fetched images.
- **Typography:** System sans for controls, serif fallback for editorial headlines. No external font requests.
- **Hierarchy:** Big space numbers and dates, clear confirmations, large hit areas, quiet metadata.
- **Motion:** Small hover raises and short entry transitions. `prefers-reduced-motion` disables animations.
- **Responsive:** Sidebar on desktop, persistent bottom tab bar on mobile, single-column forms on smaller screens.
- **Accessibility:** Semantic buttons/forms, visible focus states, labels, keyboard-operable booking modal with Esc and focus looping, legible primary controls. A professional screen-reader and contrast audit is recommended before public use.

## Future enhancements (not included in v0.1)

- Email verification / password reset / administrator MFA
- Optional guest-specific invitation or visitor QR passes
- Floor-plan editor with physically positioned parking bays
- Recurring availability templates and calendar export
- Push/email notifications and reminder preferences
- Internationalization (Romanian and English) and admin-configured building time zone
- Multiple buildings / tenant-level authorization / delegated administrators
- Accessibility testing with residents of varied ages and assistive technologies
