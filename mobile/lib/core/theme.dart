import 'package:flutter/material.dart';
import 'package:intl/intl.dart';

// Mêmes couleurs que le desktop (theme.css).
const cafePrimary = Color(0xFFA9141A);
const cafeDark = Color(0xFF3B1A0B);
const cafeCream = Color(0xFFFAF4E8);
const cafeLine = Color(0xFFE4D3BD);
const cafeRed = Color(0xFFB3261E);
const cafeGold = Color(0xFFE8AE1E);
const cafeTint = Color(0xFFF8EBDC);
const cafeRedTint = Color(0xFFFDECEB);
const cafeMuted = Color(0xFF7D6A5E);
const cafeText = Color(0xFF2B1D16);

OutlineInputBorder _inputBorder(Color color, [double width = 1]) => OutlineInputBorder(
    borderRadius: BorderRadius.circular(20), borderSide: BorderSide(color: color, width: width));

final cafeTheme = ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: cafePrimary).copyWith(
      primary: cafePrimary,
      error: cafeRed,
      surface: Colors.white,
      secondaryContainer: cafeTint,
      onSecondaryContainer: cafePrimary),
  scaffoldBackgroundColor: cafeCream,
  appBarTheme: const AppBarTheme(
      backgroundColor: cafeCream,
      foregroundColor: cafePrimary,
      scrolledUnderElevation: 0,
      titleTextStyle: TextStyle(fontSize: 22, fontWeight: FontWeight.bold, color: cafePrimary)),
  cardTheme: CardThemeData(
      color: Colors.white,
      elevation: 0,
      shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(16))),
  filledButtonTheme: FilledButtonThemeData(
      style: FilledButton.styleFrom(padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 14))),
  outlinedButtonTheme: OutlinedButtonThemeData(
      style: OutlinedButton.styleFrom(
          foregroundColor: cafePrimary, side: const BorderSide(color: cafePrimary))),
  floatingActionButtonTheme:
      const FloatingActionButtonThemeData(backgroundColor: cafePrimary, foregroundColor: Colors.white),
  inputDecorationTheme: InputDecorationTheme(
      filled: true,
      fillColor: Colors.white,
      contentPadding: const EdgeInsets.symmetric(horizontal: 18, vertical: 14),
      border: _inputBorder(cafeLine),
      enabledBorder: _inputBorder(cafeLine),
      focusedBorder: _inputBorder(cafePrimary, 2)),
  chipTheme: const ChipThemeData(
      backgroundColor: Colors.white, selectedColor: cafeTint, side: BorderSide(color: cafeLine)),
  dialogTheme: const DialogThemeData(backgroundColor: Colors.white),
  drawerTheme: const DrawerThemeData(backgroundColor: Colors.white),
  bottomSheetTheme: const BottomSheetThemeData(backgroundColor: Colors.white),
  snackBarTheme: const SnackBarThemeData(backgroundColor: cafeDark, behavior: SnackBarBehavior.floating),
);

String money(num value) => '${NumberFormat('#,##0.00', 'en_US').format(value)} MAD';
