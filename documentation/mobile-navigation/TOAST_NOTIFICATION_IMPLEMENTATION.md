# Toast Notification Implementation

Date: 2026-12-14

## Components

| File | Role |
|---|---|
| `src/contexts/ToastContext.tsx` | Reusable notification service; success/error API; duplicate suppression |
| `src/components/common/ToastHost.tsx` | Global overlay; animation; auto-dismiss; safe-area positioning |
| `App.tsx` | Wraps the navigator with `ToastProvider` and mounts `ToastHost` |

The toast is global, not screen-local.

## Visual Design

| Property | Implementation |
|---|---|
| Background | `#000000` |
| Width | Screen width minus 24 dp (94–96% depending on device) |
| Position | Bottom, above footer/navigation safe area |
| Corner radius | 12 dp |
| Padding | 16 dp horizontal, 15 dp vertical |
| Title | `Success` / error title, white bold 21 dp |
| Message | White/light grey 15 dp |
| Success icon | Circular grey check icon |
| Error icon | Circular pale-red close icon |
| Shadow | Soft black shadow, elevation 12 |
| Duration | 3 seconds |
| Dismissal | Automatic; no manual action required |

The implemented success capture is
`documentation/mobile-navigation/captures/03-attendance-success-toast.png`.

## Content

Check-in success:

```text
Success
Started work successfully!
```

Check-out success:

```text
Success
Ended work successfully!
```

Error examples:

```text
Unable to start work
The local GroundOps server could not be reached. Check Wi-Fi and the API URL.
```

or a server detail such as an attendance conflict. Error title is selected by
the action: `Unable to start work` or `Unable to end work`.

## Success Ordering

The dashboard does:

1. call the real backend check-in/check-out endpoint;
2. wait for a successful response;
3. update the attendance state from the response;
4. close the confirmation modal;
5. call `showSuccess(...)`.

No success toast is shown before the backend response. A failed/rejected
operation follows the catch path, closes the modal and calls `showError(...)`.

## Error Ordering

The confirmation modal is closed on failure so the error toast is not hidden
behind the native Modal layer. The message is also stored in the modal error
state for diagnostics, but the visible feedback is the global error toast.

## Duplicate Suppression

`ToastContext` records the last `kind:title:message` and timestamp. Identical
messages within 1.2 seconds are ignored. The action screen also has a
`submitting` guard and the backend has a transaction/application lock, so
duplicate callbacks cannot create repeated success toasts.

## Auto-Dismiss

`ToastHost` animates in, keeps the toast visible for 3000 ms, animates out and
then clears the context. New toasts cancel the previous timer and replace the
current toast.

## Verified Behaviour

- Success toast after real check-in.
- Success toast after real check-out.
- Auto-dismiss after ~3 seconds.
- Error toast when the check-in request is blocked at the network layer.
- Error toast shows no `Success` title.
- Toast width and bottom position measured in the web capture:
  `x=12`, `width=369` on a 393 dp viewport (94%).
- Error path closes the confirmation modal before the toast is visible.

## Known Limitations

- A physical Android Expo Go screenshot could not be produced in this
  environment; the visual capture is the same React Native component rendered
  through Expo web.
- The exact toast height depends on message wrapping; the reference uses a
  two-line message while longer server errors wrap naturally.
