/**
 * I2V Orbit design tokens.
 *
 * Every screen and component must use this single colour system so headers,
 * cards, buttons, borders and status colours stay consistent everywhere.
 */
export const colors = {
  // Brand
  primary: '#D71920',
  primaryDark: '#B3141A',
  primarySoft: '#FDECEC',
  primaryBorder: '#F3B4B7',
  red: '#D71920',
  redPressed: '#B3141A',

  // Surfaces
  background: '#FFFFFF',
  canvas: '#F3F5F8',
  surface: '#FFFFFF',
  surfaceAlt: '#F8FAFC',
  surfaceMuted: '#EEF2F6',
  mutedSurface: '#EEF2F6',

  // Dark chrome (headers, footer, drawer header, toast)
  header: '#0F2430',
  headerSoft: '#1B3A48',
  headerPressed: '#234554',
  black: '#0F172A',

  // Text
  ink: '#0F172A',
  text: '#0F172A',
  body: '#1E293B',
  textSecondary: '#475569',
  textMuted: '#64748B',
  placeholder: '#94A3B8',
  icon: '#475569',
  underline: '#CBD5E1',
  kycBorder: '#1E293B',
  versionText: '#94A3B8',
  copyrightText: '#64748B',
  white: '#FFFFFF',

  // Borders
  border: '#E2E8F0',
  borderStrong: '#CBD5E1',

  // Status
  error: '#B3141A',
  danger: '#B3141A',
  dangerSoft: '#FDECEC',
  dangerBorder: '#F3B4B7',
  success: '#15803D',
  successBright: '#16A34A',
  successSoft: '#DCFCE7',
  successBorder: '#86EFAC',
  warning: '#B45309',
  warningBright: '#D97706',
  warningSoft: '#FEF3C7',
  warningBorder: '#FDE68A',
  info: '#1D4ED8',
  infoSoft: '#DBEAFE',
  infoBorder: '#BFDBFE',

  // Gradients
  gradientStart: '#7F1D1D',
  gradientEnd: '#D71920',
  gradientDeepStart: '#D71920',
  gradientDeepEnd: '#B3141A',
} as const;

export const fonts = {
  regular: 'Roboto_400Regular',
  bold: 'Roboto_700Bold',
} as const;
