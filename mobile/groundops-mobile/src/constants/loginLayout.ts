export const LOGIN_REFERENCE = {
  width: 1080,
  contentTop: 127,
  contentBottom: 2207,
  contentHeight: 2080,
  kyc: { top: 150, right: 31, width: 165, height: 89, radius: 22 },
  logo: { top: 545, width: 387, height: 288.7 },
  field: { left: 54, right: 54, iconInset: 37, textInset: 150, rightInset: 37 },
  username: { top: 1114, underlineTop: 1220 },
  password: { top: 1332, underlineTop: 1441 },
  button: { top: 1552, left: 45, right: 45, height: 140, radius: 24 },
  footer: { versionTop: 2117, copyrightTop: 2177, copyrightBottom: 2204 },
} as const;

export interface LoginLayout {
  width: number;
  safeTop: number;
  safeBottom: number;
  scaleX: number;
  scaleY: number;
  kycTop: number;
  kycRight: number;
  kycWidth: number;
  kycHeight: number;
  kycRadius: number;
  logoTop: number;
  logoWidth: number;
  logoHeight: number;
  fieldLeft: number;
  fieldWidth: number;
  fieldPadding: number;
  fieldTextMargin: number;
  usernameTop: number;
  usernameHeight: number;
  usernameUnderlineTop: number;
  passwordTop: number;
  passwordHeight: number;
  passwordUnderlineTop: number;
  lineWidth: number;
  iconSize: number;
  shieldSize: number;
  eyeSize: number;
  fieldContentHeight: number;
  buttonTop: number;
  buttonLeft: number;
  buttonWidth: number;
  buttonHeight: number;
  buttonRadius: number;
  footerBottom: number;
  footerGap: number;
  errorTop: number;
}

export function createLoginLayout(
  windowWidth: number,
  windowHeight: number,
  insetsTop: number,
  insetsBottom: number,
): LoginLayout {
  const usableHeight = Math.max(windowHeight - insetsTop - insetsBottom, 1);
  const scaleX = windowWidth / LOGIN_REFERENCE.width;
  const scaleY = usableHeight / LOGIN_REFERENCE.contentHeight;
  const x = (value: number) => value * scaleX;
  const y = (value: number) => (value - LOGIN_REFERENCE.contentTop) * scaleY;

  const fieldLeft = x(LOGIN_REFERENCE.field.left);
  const fieldWidth = windowWidth - fieldLeft - x(LOGIN_REFERENCE.field.right);
  const fieldPadding = x(LOGIN_REFERENCE.field.iconInset);
  const iconSize = x(72);
  const textMargin = x(LOGIN_REFERENCE.field.textInset) - fieldPadding - iconSize;

  return {
    width: windowWidth,
    safeTop: insetsTop,
    safeBottom: insetsBottom,
    scaleX,
    scaleY,
    kycTop: insetsTop + y(LOGIN_REFERENCE.kyc.top),
    kycRight: x(LOGIN_REFERENCE.kyc.right),
    kycWidth: x(LOGIN_REFERENCE.kyc.width),
    kycHeight: x(LOGIN_REFERENCE.kyc.height),
    kycRadius: x(LOGIN_REFERENCE.kyc.radius),
    logoTop: insetsTop + y(LOGIN_REFERENCE.logo.top),
    logoWidth: x(LOGIN_REFERENCE.logo.width),
    logoHeight: x(LOGIN_REFERENCE.logo.height),
    fieldLeft,
    fieldWidth,
    fieldPadding,
    fieldContentHeight: x(66),
    fieldTextMargin: textMargin,
    usernameTop: insetsTop + y(LOGIN_REFERENCE.username.top),
    usernameHeight:
      y(LOGIN_REFERENCE.username.underlineTop) - y(LOGIN_REFERENCE.username.top),
    usernameUnderlineTop: insetsTop + y(LOGIN_REFERENCE.username.underlineTop),
    passwordTop: insetsTop + y(LOGIN_REFERENCE.password.top),
    passwordHeight:
      y(LOGIN_REFERENCE.password.underlineTop) - y(LOGIN_REFERENCE.password.top),
    passwordUnderlineTop: insetsTop + y(LOGIN_REFERENCE.password.underlineTop),
    lineWidth: Math.max(1, x(4.2)),
    iconSize,
    shieldSize: x(72),
    eyeSize: x(72),
    buttonTop: insetsTop + y(LOGIN_REFERENCE.button.top),
    buttonLeft: x(LOGIN_REFERENCE.button.left),
    buttonWidth:
      windowWidth - x(LOGIN_REFERENCE.button.left) - x(LOGIN_REFERENCE.button.right),
    buttonHeight: x(LOGIN_REFERENCE.button.height),
    buttonRadius: x(LOGIN_REFERENCE.button.radius),
    footerBottom: insetsBottom - x(5),
    footerGap: Math.max(
      4,
      y(LOGIN_REFERENCE.footer.copyrightTop) -
        y(LOGIN_REFERENCE.footer.versionTop) -
        14,
    ),
    errorTop: insetsTop + y(LOGIN_REFERENCE.password.underlineTop) + x(24),
  };
}
