import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

class LbColors {
  const LbColors._();

  // One UI 9 neutral + semantic tokens [DECODED]
  static const Color white = Color(0xFFFCFCFF);
  static const Color link = Color(0xFF3E91FF);
  static const Color accent = Color(0xFF3E91FF);
  static const Color accentDark = Color(0xFF5FA4FF);
  static const Color accentLight = Color(0xFF5FA4FF);
  static const Color toggleActive = Color(0xFF3E91FF);
  static const Color toggleActiveDark = Color(0xFF5FA4FF);
  static const Color toggleInactive = Color(0xFFCCCCCE);
  static const Color toggleInactiveDark = Color(0xFF4D4D52);
  static const Color warning = Color(0xFFE8453C);
  static const Color warningDark = Color(0xFFFF6B61);
  static const Color positive = Color(0xFF25B871);
  static const Color positiveDark = Color(0xFF197E70);
}

@immutable
class LbPalette {
  const LbPalette({
    required this.background,
    required this.surface,
    required this.surfaceSoft,
    required this.surfaceRaised,
    required this.pressedOverlay,
    required this.warningSurface,
    required this.textPrimary,
    required this.textSecondary,
    required this.textMuted,
    required this.accent,
    required this.accentStrong,
    required this.navForegroundActive,
    required this.navForegroundInactive,
    required this.toggleTrackActive,
    required this.toggleTrackInactive,
    required this.toggleThumb,
    required this.divider,
    required this.navBorder,
    required this.navBlurTint,
    required this.navActiveFill,
    required this.recentSeparator,
    required this.chevron,
    required this.link,
    required this.warning,
    required this.shadowOuter,
    required this.shadowInner,
    required this.shadowHighlight,
    required this.thumbBorder,
  });

  final Color background;
  final Color surface;
  final Color surfaceSoft;
  final Color surfaceRaised;
  final Color pressedOverlay;
  final Color warningSurface;
  final Color textPrimary;
  final Color textSecondary;
  final Color textMuted;
  final Color accent;
  final Color accentStrong;
  final Color navForegroundActive;
  final Color navForegroundInactive;
  final Color toggleTrackActive;
  final Color toggleTrackInactive;
  final Color toggleThumb;
  final Color divider;
  final Color navBorder;
  final Color navBlurTint;
  final Color navActiveFill;
  final Color recentSeparator;
  final Color chevron;
  final Color link;
  final Color warning;
  final Color shadowOuter;
  final Color shadowInner;
  final Color shadowHighlight;
  final Color thumbBorder;

  static const LbPalette dark = LbPalette(
    // One UI 9 dark gray scale [DECODED]
    background: Color(0xFF010102),
    surface: Color(0xFF17171A),
    surfaceSoft: Color(0xFF252528),
    surfaceRaised: Color(0xFF252528),
    pressedOverlay: Color(0x33FFFFFF),
    warningSurface: Color(0xFF2A1918),
    textPrimary: Color(0xFFFCFCFF),
    textSecondary: Color(0xFFA3A3A7),
    textMuted: Color(0xFF848487),
    accent: LbColors.accentDark,
    accentStrong: LbColors.accentDark,
    navForegroundActive: Color(0xFFFCFCFF),
    navForegroundInactive: Color(0xFFA3A3A7),
    toggleTrackActive: LbColors.toggleActiveDark,
    toggleTrackInactive: LbColors.toggleInactiveDark,
    toggleThumb: LbColors.white,
    divider: Color(0x1AFFFFFF),
    navBorder: Color(0x1FFFFFFF),
    navBlurTint: Color(0xCC3A3A3D),
    navActiveFill: Color(0x3DFFFFFF),
    recentSeparator: Color(0x1AFFFFFF),
    chevron: Color(0xFF848487),
    link: LbColors.accentDark,
    warning: LbColors.warningDark,
    shadowOuter: Color(0x00000000),
    shadowInner: Color(0x00000000),
    shadowHighlight: Color(0x1FFFFFFF),
    thumbBorder: Color(0x14FFFFFF),
  );

  static const LbPalette light = LbPalette(
    // One UI 9 light gray scale [DECODED]
    background: Color(0xFFF3F3F5),
    surface: Color(0xFFFCFCFF),
    surfaceSoft: Color(0xFFE9E9EC),
    surfaceRaised: Color(0xFFFCFCFF),
    pressedOverlay: Color(0x1A000000),
    warningSurface: Color(0xFFFCECEB),
    textPrimary: Color(0xFF010102),
    textSecondary: Color(0xFF636368),
    textMuted: Color(0xFF848487),
    accent: LbColors.accent,
    accentStrong: LbColors.accent,
    navForegroundActive: Color(0xFF010102),
    navForegroundInactive: Color(0xFF636368),
    toggleTrackActive: LbColors.toggleActive,
    toggleTrackInactive: LbColors.toggleInactive,
    toggleThumb: LbColors.white,
    divider: Color(0x14000000),
    navBorder: Color(0x0D000000),
    navBlurTint: Color(0xCCFCFCFF),
    navActiveFill: Color(0x21000000),
    recentSeparator: Color(0x14000000),
    chevron: Color(0xFF848487),
    link: LbColors.link,
    warning: LbColors.warning,
    shadowOuter: Color(0x14000000),
    shadowInner: Color(0x0A000000),
    shadowHighlight: Color(0x0DFFFFFF),
    thumbBorder: Color(0x14000000),
  );

  static LbPalette of(BuildContext context) {
    return Theme.of(context).brightness == Brightness.light ? light : dark;
  }
}

class LbAppTheme {
  const LbAppTheme._();

  static ThemeData light() =>
      _themeFor(brightness: Brightness.light, palette: LbPalette.light);

  static ThemeData dark() =>
      _themeFor(brightness: Brightness.dark, palette: LbPalette.dark);

  static ThemeData _themeFor({
    required Brightness brightness,
    required LbPalette palette,
  }) {
    final ColorScheme baseScheme = brightness == Brightness.light
        ? const ColorScheme.light()
        : const ColorScheme.dark();

    return ThemeData(
      brightness: brightness,
      useMaterial3: false,
      fontFamily: LbTextStyles.fontFamily,
      splashFactory: NoSplash.splashFactory,
      highlightColor: Colors.transparent,
      hoverColor: Colors.transparent,
      scaffoldBackgroundColor: palette.background,
      canvasColor: palette.surface,
      colorScheme: baseScheme.copyWith(
        primary: palette.navForegroundActive,
        secondary: palette.accent,
        surface: palette.surface,
        onSurface: palette.textPrimary,
      ),
    );
  }

  static SystemUiOverlayStyle overlayStyle(Brightness brightness) {
    final bool isLight = brightness == Brightness.light;

    return SystemUiOverlayStyle(
      statusBarColor: Colors.transparent,
      statusBarIconBrightness: isLight ? Brightness.dark : Brightness.light,
      statusBarBrightness: isLight ? Brightness.light : Brightness.dark,
      systemNavigationBarColor: Colors.transparent,
      systemNavigationBarIconBrightness: isLight
          ? Brightness.dark
          : Brightness.light,
      systemNavigationBarDividerColor: Colors.transparent,
      systemStatusBarContrastEnforced: false,
      systemNavigationBarContrastEnforced: false,
    );
  }
}

class LbSpacing {
  const LbSpacing._();

  static const double xs = 6;
  static const double sm = 10;
  static const double md = 16;
  static const double lg = 24;
  static const double xl = 32;

  static const double screenHorizontal = 10;
  static const double heroTopInset = 60;
  static const double detailTopInset = 10;
  static const double titleToCardGap = 16;
  static const double recentSectionGap = 8;
  static const double screenBottom = 96;
  static const double statusCardPadding = 20;
  static const double statusCardMinHeight = 132;
  static const double statusCardToggleTopOffset = 2;
  static const double profileCardHeight = 84;
  static const double profileCardAvatarSize = 52;
  static const double profileCardIconSize = 24;
  static const double profileCardGap = 16;
  static const double statCardGap = 10;
  static const double statsToRecentGap = 16;
  static const double statCardPadding = 14;
  static const double statCardAspectRatio = 1.08;
  static const double statCardIcon = 28;
  static const double statCardIconGap = 8;
  static const double recentRowHeight = 60;
  static const double recentAvatarSize = 28;
  static const double recentAvatarGap = 14;
  static const double recentChevronSize = 18;
  static const double recentSeparatorThickness = 1;
  static const double recentEmptyStateHeight = 240;
  static const double listRowHeight = 68;
  static const double listLeadingSize = 36;
  static const double listLeadingIconSize = 20;
  static const double listLeadingGap = 16;
  static const double listTextOnlyInset = 10;
  static const double listTrailingGap = 12;
  static const double listAccessoryWidth = 40;
  static const double listTrailingIconSize = 24;
  static const double listTrailingStatusGap = 8;
  static const double listTrailingChevronIconGap = 4;
  static const double listDividerTrailingInset = 16;
  static const double listPressedRadius = 16;
  static const double listDescriptionIconSize = 20;
  static const double listDescriptionIconGap = 8;
  static const double descriptionPopoverMaxWidth = 330;
  static const double descriptionPopoverHorizontalInset = 18;
  static const double descriptionPopoverVerticalGap = 10;
  static const double descriptionPopoverArrowWidth = 42;
  static const double descriptionPopoverArrowHeight = 18;
  static const double descriptionPopoverPaddingHorizontal = 18;
  static const double descriptionPopoverPaddingVertical = 14;
  static const double inlineSuffixLift = 3;
  static const double sliderTrackHeight = 28;
  static const double sliderThumbSize = 18;
  static const double sliderIconBadgeSize = 34;
  static const double sliderSectionGap = 18;
  static const double sliderValueGap = 12;
  static const double sliderEndInset = 5;
  static const double sliderActiveThumbOffset = 5;
  static const double headerIconSize = 24;
  static const double headerIconTopInset = 0;
  static const double detailBackIconSize = 24;
  static const double detailHeaderGap = 12;
  static const double detailSectionGap = 16;
  static const double detailTitleGap = 16;
  static const double sectionActionGap = 12;
  static const double selectionIndicatorSize = 26;
  static const double selectionIndicatorInnerSize = 16;
  static const double selectionIndicatorStroke = 2.5;
  static const double appsLoadingHeight = 220;
  static const double appsLoadingSpinnerSize = 48;
  static const double appsLoadingStroke = 4;
  static const double appsLoadingTextGap = 16;
  static const double modalSheetHandleWidth = 44;
  static const double modalSheetHandleHeight = 4;
  static const double modalSheetTopPadding = 12;
  static const double modalSheetContentTopGap = 18;
  static const double modalSheetEntranceOffset = 48;
  static const double searchPillHeight = 46;
  static const double searchPillCollapsedSize = 46;
  static const double searchPillBottomGap = 8;
  static const double searchPillKeyboardGap = 8;
  static const double searchPillReservedHeight = 76;
  static const double searchPillHorizontalPadding = 18;
  static const double searchPillIconSize = 22;
  static const double searchPillCloseIconSize = 22;
  static const double searchPillInputGap = 10;
  static const double searchPillExpandedInset = 8;
  static const double bottomNavHeight = 56;
  static const double bottomNavMarginBottom = 8;
  static const double bottomNavHorizontalInset = 24;
  static const double bottomNavMaxWidth = 300;
  static const double bottomNavBlur = 24;
  static const double bottomNavInnerPadding = 4;
  static const double bottomNavHighlightInset = 0;
  static const double bottomNavItemGap = 0;
  static const double bottomNavIconSize = 24;
  static const double bottomNavItemHorizontalPadding = 8;
  static const double bottomNavItemActiveHorizontalPadding = 12;
  static const double bottomNavItemVerticalPadding = 4;
  static const double bottomNavItemActiveVerticalPadding = 4;
  static const double bottomNavLabelGap = 2;
  static const double bottomNavShadowBlur = 12;
  static const double bottomNavShadowOffsetY = 4;
  static const double topActionPillHeight = 48;
  static const double edgeVeilBottomHeight = 117;
  static const double edgeVeilTopExtra = 35;
  static const double toggleWidth = 46;
  static const double toggleHeight = 26;
  static const double togglePadding = 3;
  static const double toggleThumbSize = 20;
  static const double toggleThumbStretch = 6;
  static const double toggleThumbRadius = 10;
  static const double shadowOffsetY = 2;
  static const double shadowBlur = 4;
}

class LbRadius {
  const LbRadius._();

  // One UI 9 radii [DECODED]
  static const double card = 26;
  static const double smallCard = 26;
  static const double panel = 28;
  static const double nav = 999;
  static const double avatar = 999;
}

class LbEffects {
  const LbEffects._();

  static const double modalSheetBackdropBlur = 30;
  static const double modalSheetBackdropTint = 0.08;
  static const double descriptionPopoverBackdropBlur = 24;
  static const double descriptionPopoverBackdropAlpha = 0.92;
  static const double descriptionPopoverShadowAlpha = 0.16;
  static const double descriptionPopoverShadowBlur = 12;
  static const double descriptionPopoverShadowOffsetY = 8;
  static const double descriptionPopoverAmbientShadowAlpha = 0.06;
  static const double descriptionPopoverAmbientShadowBlur = 6;
}

class LbMotion {
  const LbMotion._();

  // One UI 9 decelerate-dominant motion [DECODED]
  static const Curve defaultCurve = Cubic(0.22, 0.25, 0, 1);
  static const Curve pushCurve = Cubic(0.22, 0.5, 0, 1);
  static const Curve exitCurve = Cubic(0.4, 0, 1, 1);
  static const Duration recoilPressDuration = Duration(milliseconds: 100);
  static const Duration recoilReleaseDuration = Duration(milliseconds: 350);
  static const double recoilCardScale = 0.98;
  static const double recoilButtonScale = 0.96;
  static const double recoilRowScale = 0.99;

  static const double detailRouteBackgroundShift = 140;
  static const double detailRouteBackgroundShiftStart = 0.0;
  static const Duration bottomNavHighlightReleaseDuration = Duration(
    milliseconds: 350,
  );
  static const double bottomNavHighlightTapScale = 0.92;
  static const double bottomNavHighlightDragScale = 0.94;
  static const double bottomNavHighlightSwipeScale = 0.95;
  static const double bottomNavHighlightReleaseOvershoot = 1.0;
  static const double modalSheetDismissThreshold = 0.2;
  static const double modalSheetDismissVelocity = 980;
}

class LbTextStyles {
  const LbTextStyles._();

  // Device default sans so Samsung devices render native One UI Sans
  static const String? fontFamily = null;

  static const TextStyle display = TextStyle(
    fontFamily: fontFamily,
    fontSize: 32,
    fontWeight: FontWeight.w700,
    height: 1.18,
    letterSpacing: -0.4,
  );

  static const TextStyle cardTitle = TextStyle(
    fontFamily: fontFamily,
    fontSize: 20,
    fontWeight: FontWeight.w600,
    height: 1.25,
    letterSpacing: -0.2,
  );

  static const TextStyle title = TextStyle(
    fontFamily: fontFamily,
    fontSize: 17,
    fontWeight: FontWeight.w400,
    height: 1.28,
    letterSpacing: -0.1,
  );

  static const TextStyle detailTitle = TextStyle(
    fontFamily: fontFamily,
    fontSize: 19,
    fontWeight: FontWeight.w600,
    height: 1.25,
    letterSpacing: -0.2,
  );

  static const TextStyle sectionHeader = TextStyle(
    fontFamily: fontFamily,
    fontSize: 14,
    fontWeight: FontWeight.w600,
    height: 1.28,
    letterSpacing: 0.0,
  );

  static const TextStyle body = TextStyle(
    fontFamily: fontFamily,
    fontSize: 14,
    fontWeight: FontWeight.w400,
    height: 1.38,
    letterSpacing: 0.0,
  );

  static const TextStyle caption = TextStyle(
    fontFamily: fontFamily,
    fontSize: 12,
    fontWeight: FontWeight.w400,
    height: 1.33,
    letterSpacing: 0.0,
  );

  static const TextStyle statTitle = TextStyle(
    fontFamily: fontFamily,
    fontSize: 14,
    fontWeight: FontWeight.w600,
    height: 1.25,
    letterSpacing: -0.1,
  );

  static const TextStyle statCaption = TextStyle(
    fontFamily: fontFamily,
    fontSize: 12,
    fontWeight: FontWeight.w400,
    height: 1.25,
    letterSpacing: 0.0,
  );

  static const TextStyle inlineSuffix = TextStyle(
    fontFamily: fontFamily,
    fontSize: 11,
    fontWeight: FontWeight.w500,
    height: 1,
    letterSpacing: 0.0,
  );

  static const TextStyle navLabel = TextStyle(
    fontFamily: fontFamily,
    fontSize: 10,
    fontWeight: FontWeight.w500,
    height: 1.25,
    letterSpacing: 0.0,
  );
}
