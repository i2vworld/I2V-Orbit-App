# Remaining Limitations

Date: 2026-12-14

1. The activity form is a functional generic activity form built on the
   existing `GeneralActivities` write workflow. It does not replicate every
   legacy activity-specific field (photos, GPS, participants, expense, brand
   pickers, etc.).
2. No dedicated Farmer Meeting form existed in the current mobile project; the
   existing AddActivity form was extended/repurposed rather than creating a
   separate duplicate workflow.
3. Category/item data is intentionally small and unpaginated. The API can add
   paging later if the master data grows.
4. The display name for `LC0046` uses the longer `GO_Training/Review` name found
   in its Lookup rows because the category master still stores `GO_Training`.
   This is database inconsistency, not a hardcoded display list.
5. RN Web does not render native Android status/nav chrome. The comparison
   composites those areas from the reference; no physical Android device was
   available.
6. Screen 3 scroll-offset differs by one partially visible previous line.
7. Category/item master data has no per-user visibility table beyond tenant and
   feature access. If category-level RBAC is introduced later, it must be
   enforced server-side.
8. The form does not yet attach media or location; those are outside the
   current backend contract and reference scope.