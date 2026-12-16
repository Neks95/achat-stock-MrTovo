-- ============================================================
-- Système d'information : Gestion des achats et du stock
-- Script d'initialisation : base de données + utilisateur dédié
-- SGBD : MariaDB / MySQL
-- ATTENTION : ce script recrée complètement la base achat_stock
-- ============================================================
SET NAMES utf8mb4;

DROP DATABASE IF EXISTS achat_stock;
CREATE DATABASE achat_stock
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

-- Utilisateur dédié à l'application
CREATE USER IF NOT EXISTS 'achat_user'@'localhost' IDENTIFIED BY 'achat2026';
ALTER USER 'achat_user'@'localhost' IDENTIFIED BY 'achat2026';
CREATE USER IF NOT EXISTS 'achat_user'@'127.0.0.1' IDENTIFIED BY 'achat2026';
ALTER USER 'achat_user'@'127.0.0.1' IDENTIFIED BY 'achat2026';

GRANT ALL PRIVILEGES ON achat_stock.* TO 'achat_user'@'localhost';
GRANT ALL PRIVILEGES ON achat_stock.* TO 'achat_user'@'127.0.0.1';
FLUSH PRIVILEGES;

USE achat_stock;
