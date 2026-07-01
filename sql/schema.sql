CREATE DATABASE IF NOT EXISTS pr_review
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE pr_review;

CREATE TABLE IF NOT EXISTS review_task (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  pr_url VARCHAR(512) NOT NULL,
  repo_owner VARCHAR(128),
  repo_name VARCHAR(128),
  pr_number INT,
  title VARCHAR(512),
  author VARCHAR(128),
  base_branch VARCHAR(128),
  head_branch VARCHAR(128),
  base_sha VARCHAR(64),
  head_sha VARCHAR(64),
  status VARCHAR(32) NOT NULL,
  summary MEDIUMTEXT,
  risk_level VARCHAR(32),
  error_message MEDIUMTEXT,
  changed_file_count INT,
  additions INT,
  deletions INT,
  created_at DATETIME,
  updated_at DATETIME,
  INDEX idx_review_task_created_at (created_at),
  INDEX idx_review_task_repo_pr (repo_owner, repo_name, pr_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS changed_file (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id BIGINT NOT NULL,
  file_path VARCHAR(512) NOT NULL,
  status VARCHAR(32),
  additions INT,
  deletions INT,
  changes INT,
  patch MEDIUMTEXT,
  risk_level VARCHAR(32),
  created_at DATETIME,
  INDEX idx_changed_file_task_id (task_id),
  INDEX idx_changed_file_path (file_path)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS review_finding (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id BIGINT NOT NULL,
  file_id BIGINT,
  file_path VARCHAR(512),
  line_number INT,
  severity VARCHAR(16),
  confidence VARCHAR(16),
  category VARCHAR(64),
  title VARCHAR(255),
  description MEDIUMTEXT,
  suggestion MEDIUMTEXT,
  status VARCHAR(32),
  created_at DATETIME,
  INDEX idx_review_finding_task_id (task_id),
  INDEX idx_review_finding_file_id (file_id),
  INDEX idx_review_finding_severity (severity)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
