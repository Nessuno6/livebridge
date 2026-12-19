import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../../theme/livebridge_tokens.dart';
import '../../utils/livebridge_haptics.dart';
import 'lb_icon.dart';
import 'lb_swipe_dismiss_detail.dart';
import 'oneui_chrome.dart';

class LbDetailScreen extends StatefulWidget {
  const LbDetailScreen({
    super.key,
    required this.title,
    required this.children,
    this.trailing,
    this.avoidKeyboard = false,
    this.floatingBottom,
    this.floatingBottomReservedHeight = 0,
  });

  final bool avoidKeyboard;
  final String title;
  final List<Widget> children;
  final Widget? trailing;
  final Widget? floatingBottom;
  final double floatingBottomReservedHeight;

  @override
  State<LbDetailScreen> createState() => _LbDetailScreenState();
}

class _LbDetailScreenState extends State<LbDetailScreen> {
  final ScrollController _scrollController = ScrollController();

  @override
  void dispose() {
    _scrollController.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final LbPalette palette = LbPalette.of(context);
    final double topInset = MediaQuery.paddingOf(context).top;
    final double bottomInset = MediaQuery.paddingOf(context).bottom;
    final Brightness brightness = Theme.of(context).brightness;

    return AnnotatedRegion<SystemUiOverlayStyle>(
      value: LbAppTheme.overlayStyle(brightness),
      child: PopScope(
        canPop: true,
        child: Scaffold(
          resizeToAvoidBottomInset: widget.avoidKeyboard,
          backgroundColor: Colors.transparent,
          body: LbSwipeDismissDetail(
            child: ColoredBox(
              color: palette.background,
              child: LayoutBuilder(
                builder: (BuildContext context, BoxConstraints constraints) {
                  return Stack(
                    children: <Widget>[
                      PrimaryScrollController(
                        controller: _scrollController,
                        child: SingleChildScrollView(
                          controller: _scrollController,
                          physics: const BouncingScrollPhysics(),
                          padding: EdgeInsets.fromLTRB(
                            LbSpacing.screenHorizontal,
                            topInset +
                                LbSpacing.topActionPillHeight +
                                28,
                            LbSpacing.screenHorizontal,
                            LbSpacing.screenBottom +
                                bottomInset +
                                widget.floatingBottomReservedHeight,
                          ),
                          child: Center(
                            child: ConstrainedBox(
                              constraints: BoxConstraints(
                                minHeight: constraints.maxHeight,
                                maxWidth: 680,
                              ),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.start,
                                children: <Widget>[
                                  ...widget.children,
                                ],
                              ),
                            ),
                          ),
                        ),
                      ),
                      Positioned(
                        top: 0,
                        left: 0,
                        right: 0,
                        child: OneUiEdgeVeil.top(
                          height: topInset +
                              LbSpacing.topActionPillHeight +
                              LbSpacing.edgeVeilTopExtra,
                        ),
                      ),
                      Positioned(
                        top: topInset + 10,
                        left: 12,
                        right: 12,
                        child: Row(
                          children: <Widget>[
                            OneUiRecoil(
                              pressedScale: LbMotion.recoilButtonScale,
                              onTap: () {
                                unawaited(LiveBridgeHaptics.selection());
                                Navigator.of(context).maybePop();
                              },
                              child: OneUiGlassPill(
                                height: LbSpacing.topActionPillHeight,
                                padding: EdgeInsets.zero,
                                child: SizedBox(
                                  width: LbSpacing.topActionPillHeight,
                                  height: LbSpacing.topActionPillHeight,
                                  child: Center(
                                    child: LbIcon(
                                      symbol: LbIconSymbol.back,
                                      size: LbSpacing.detailBackIconSize,
                                      color: palette.textPrimary,
                                    ),
                                  ),
                                ),
                              ),
                            ),
                            const SizedBox(width: LbSpacing.detailHeaderGap),
                            Expanded(
                              child: Text(
                                widget.title,
                                maxLines: 1,
                                overflow: TextOverflow.ellipsis,
                                style: LbTextStyles.detailTitle.copyWith(
                                  color: palette.textPrimary,
                                ),
                              ),
                            ),
                            if (widget.trailing != null) ...<Widget>[
                              const SizedBox(width: LbSpacing.sm),
                              OneUiGlassPill(
                                height: LbSpacing.topActionPillHeight,
                                padding: const EdgeInsets.symmetric(
                                  horizontal: 10,
                                ),
                                child: Center(child: widget.trailing!),
                              ),
                            ],
                          ],
                        ),
                      ),
                      if (widget.floatingBottom != null) widget.floatingBottom!,
                    ],
                  );
                },
              ),
            ),
          ),
        ),
      ),
    );
  }
}
