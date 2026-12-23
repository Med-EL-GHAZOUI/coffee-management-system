import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

// Mêmes couleurs que le desktop (theme.css).
const cafeGreen = Color(0xFF05552C);
const cafeDark = Color(0xFF06231A);
const cafeCream = Color(0xFFF3F2E3);
const cafeLine = Color(0xFFC9D6C8);
const cafeRed = Color(0xFFB3261E);
const cafeOrange = Color(0xFFF0A030);
const cafeTint = Color(0xFFEAF2EA);
const cafeRedTint = Color(0xFFFDECEB);
const cafeMuted = Color(0xFF6B746C);
const cafeText = Color(0xFF222A25);

OutlineInputBorder _inputBorder(Color color, [double width = 1]) => OutlineInputBorder(
    borderRadius: BorderRadius.circular(20), borderSide: BorderSide(color: color, width: width));

final cafeTheme = ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: cafeGreen).copyWith(
      primary: cafeGreen,
      error: cafeRed,
      surface: Colors.white,
      secondaryContainer: cafeTint,
      onSecondaryContainer: cafeGreen),
  scaffoldBackgroundColor: cafeCream,
  appBarTheme: const AppBarTheme(
      backgroundColor: cafeCream,
      foregroundColor: cafeGreen,
      scrolledUnderElevation: 0,
      titleTextStyle: TextStyle(fontSize: 22, fontWeight: FontWeight.bold, color: cafeGreen)),
  cardTheme: CardThemeData(
      color: Colors.white,
      elevation: 0,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16))),
  filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14))),
  outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
          foregroundColor: cafeGreen, side: const BorderSide(color: cafeGreen))),
  floatingActionButtonTheme:
      const FloatingActionButtonThemeData(backgroundColor: cafeGreen, foregroundColor: Colors.white),
  inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: Colors.white,
      contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 14),
      border: _inputBorder(cafeLine),
      enabledBorder: _inputBorder(cafeLine),
      focusedBorder: _inputBorder(cafeGreen, 2)),
  chipTheme: const ChipThemeData(
      backgroundColor: Colors.white, selectedColor: cafeTint, side: BorderSide(color: cafeLine)),
  dialogTheme: const DialogThemeData(backgroundColor: Colors.white),
  drawerTheme: const DrawerThemeData(backgroundColor: Colors.white),
  bottomSheetTheme: const BottomSheetThemeData(backgroundColor: Colors.white),
  snackBarTheme: const SnackBarThemeData(backgroundColor: cafeDark, behavior: SnackBarBehavior.floating),
);

String money(num value) => '${NumberFormat('#,##0.00', 'en_US').format(value)} MAD';
