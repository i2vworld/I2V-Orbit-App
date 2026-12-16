export const FARMER_ENGAGEMENT_CATEGORY_ID = 'LC0043';
export const FARMER_ENGAGEMENT_CATEGORY_CODE = 'LC0043';
export const FARMER_ENGAGEMENT_CATEGORY_NAME = 'Farmer Engagement';

export const FARMER_ENGAGEMENT_ACTIVITY_IDS = [
  'LKP0518',
  'LKP0519',
  'LKP0520',
  'LKP0521',
  'LKP0522',
  'LKP0523',
  'LKP0524',
  'LKP0525',
  'LKP0526',
  'LKP0527',
] as const;

const FARMER_ENGAGEMENT_ACTIVITY_SET = new Set<string>(FARMER_ENGAGEMENT_ACTIVITY_IDS);

export function isFarmerEngagementActivityId(value: string | null | undefined): boolean {
  return typeof value === 'string' && FARMER_ENGAGEMENT_ACTIVITY_SET.has(value.trim().toUpperCase());
}
