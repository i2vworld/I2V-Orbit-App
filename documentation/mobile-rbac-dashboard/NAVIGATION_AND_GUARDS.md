# Navigation and Route Guards

Date: 2026-12-14

## New Routes

```text
AddActivity
Cpdemos
SeedDemos
AddDemo { source: 'CP' | 'SEED' }
Expenses
AddExpense
AddLeave
```

Existing routes were retained. `AddDemo` is the only route with a parameter.

## Guarding

`src/components/auth/FeatureGuard.tsx` exports:

- `FeatureGate`: component wrapper used by screens with dynamic feature ids;
- `withFeatureGuard(Component, featureId)`: HOC used directly in the stack.

`AppNavigator` applies:

| Route | Feature |
|---|---|
| Leaves | `FT0032` |
| AddLeave | `FT0032` |
| AddActivity | `FT0028` |
| Cpdemos | `FT0029` |
| SeedDemos | `FT0030` |
| Expenses | `FT0031` |
| AddExpense | `FT0031` |
| AddDemo | dynamic `FT0029` or `FT0030` from route source |

The AddDemo screen uses `FeatureGate` because its feature id depends on the
selected demo source.

## Guard States

```text
permissionLoading -> spinner + "Checking access..."
permissionError   -> access error + Retry
not granted       -> "Access restricted" + Go back
granted           -> render screen
```

The guard checks `featureId` and `granted`; it does not check role names,
aliases or menu labels.

## Backend Defence

The route guard is a UX control, not the security boundary. The backend
`MobileWorkspaceService` independently checks the effective feature and the
read-only flag before every read/write. A caller that bypasses the mobile guard
still receives 403 from the API when the feature is missing or read-only.