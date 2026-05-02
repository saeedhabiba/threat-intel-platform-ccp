-- ─────────────────────────────────────────────────────────────────
-- Threat Intelligence Platform - MySQL Schema
-- Database: threat_intel_db
-- ─────────────────────────────────────────────────────────────────

CREATE DATABASE IF NOT EXISTS threat_intel_db;
USE threat_intel_db;

-- ─── IOC Table ────────────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS ioc (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    value           VARCHAR(255) NOT NULL,
    type            ENUM('IP_ADDRESS', 'DOMAIN', 'HOSTNAME', 'UNKNOWN') NOT NULL,
    source          VARCHAR(50) NOT NULL,
    description     TEXT,
    severity_score  INT NOT NULL DEFAULT 0,
    severity        ENUM('LOW', 'MEDIUM', 'HIGH', 'CRITICAL') NOT NULL DEFAULT 'LOW',
    ranking_reason  TEXT,
    extracted_at    DATETIME,
    ranked_at       DATETIME,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uq_ioc_value_source (value, source)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ─── Ingestion Log Table ──────────────────────────────────────────
CREATE TABLE IF NOT EXISTS ingestion_log (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    source          VARCHAR(50) NOT NULL,
    total_fetched   INT NOT NULL DEFAULT 0,
    total_extracted INT NOT NULL DEFAULT 0,
    status          ENUM('SUCCESS', 'FAILED', 'PARTIAL') NOT NULL,
    error_message   TEXT,
    created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ─── Indexes for performance ──────────────────────────────────────
CREATE INDEX IF NOT EXISTS idx_ioc_severity ON ioc(severity);
CREATE INDEX IF NOT EXISTS idx_ioc_source ON ioc(source);
CREATE INDEX IF NOT EXISTS idx_ioc_type ON ioc(type);
CREATE INDEX IF NOT EXISTS idx_ioc_score ON ioc(severity_score);
CREATE INDEX IF NOT EXISTS idx_ioc_created ON ioc(created_at);

-- ─── Initial seed data (optional demo data) ───────────────────────
INSERT IGNORE INTO ioc (value, type, source, description, severity_score, severity, ranking_reason, extracted_at, ranked_at)
VALUES
  ('185.220.101.3',    'IP_ADDRESS', 'ABUSEIPDB', 'TOR exit node - high abuse score',        88, 'CRITICAL', 'Known TOR exit node, score 88', NOW(), NOW()),
  ('45.33.32.156',     'IP_ADDRESS', 'ABUSEIPDB', 'Port scanning origin, abuse score 88',    75, 'HIGH',     'Repeated port scanning, score 75', NOW(), NOW()),
  ('malware.example.com', 'DOMAIN', 'ALIENVAULT', 'Malware C2 domain',                       82, 'CRITICAL', 'C2 domain with malware keyword, score 82', NOW(), NOW()),
  ('phishing.badsite.net','DOMAIN', 'ALIENVAULT', 'Active phishing campaign',                 67, 'HIGH',     'Phishing campaign domain, score 67', NOW(), NOW()),
  ('91.108.4.20',      'IP_ADDRESS', 'ABUSEIPDB', 'Suspicious activity from Ukraine',        55, 'HIGH',     'Moderate abuse score, suspicious range', NOW(), NOW()),
  ('cryptominer.biz',  'DOMAIN',    'ALIENVAULT', 'Crypto mining script distributor',        48, 'MEDIUM',   'Crypto mining domain, .biz TLD', NOW(), NOW()),
  ('198.51.100.42',    'IP_ADDRESS', 'ABUSEIPDB', 'Confirmed abuse, confidence 99',          95, 'CRITICAL', 'Highest confidence abuse IP, score 95', NOW(), NOW()),
  ('evil-cdn.xyz',     'DOMAIN',    'ALIENVAULT', 'Drive-by download site',                  72, 'HIGH',     'Malicious keyword in domain, .xyz TLD', NOW(), NOW()),
  ('203.0.113.15',     'IP_ADDRESS', 'ABUSEIPDB', 'Brazilian botnet node',                   38, 'MEDIUM',   'Moderate risk botnet node', NOW(), NOW()),
  ('spyware-hub.cn',   'DOMAIN',    'ALIENVAULT', 'Spyware distribution hub',                79, 'CRITICAL', 'Spyware keyword + .cn TLD', NOW(), NOW());
