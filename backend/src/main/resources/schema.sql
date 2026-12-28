CREATE TABLE IF NOT EXISTS users (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(190) NOT NULL UNIQUE,
  name VARCHAR(60) NOT NULL,
  password_hash VARCHAR(200) NOT NULL,
  role VARCHAR(10) NOT NULL
);
CREATE TABLE IF NOT EXISTS matches (
  id VARCHAR(40) PRIMARY KEY,
  title VARCHAR(120) NOT NULL,
  cycle INT NOT NULL,
  last_seq BIGINT NOT NULL,
  started_innings INT NOT NULL,
  started_over INT NOT NULL
);
CREATE TABLE IF NOT EXISTS balls (
  match_id VARCHAR(40) NOT NULL,
  seq BIGINT NOT NULL,
  cycle INT NOT NULL,
  innings INT NOT NULL,
  over_no INT NOT NULL,
  ball_no INT NOT NULL,
  batter VARCHAR(60) NOT NULL,
  non_striker VARCHAR(60) NOT NULL,
  bowler VARCHAR(60) NOT NULL,
  runs_bat INT NOT NULL,
  extras INT NOT NULL,
  extra_type VARCHAR(10),
  wicket_type VARCHAR(20),
  score_runs INT NOT NULL,
  score_wickets INT NOT NULL,
  score_legal INT NOT NULL,
  commentary VARCHAR(255),
  ts BIGINT NOT NULL,
  PRIMARY KEY (match_id, seq),
  INDEX idx_balls_cycle (match_id, cycle, seq)
);
CREATE TABLE IF NOT EXISTS predictions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(40) NOT NULL,
  user_id BIGINT NOT NULL,
  cycle INT NOT NULL,
  innings INT NOT NULL,
  over_no INT NOT NULL,
  bucket VARCHAR(5) NOT NULL,
  points INT,
  UNIQUE KEY one_per_over (match_id, user_id, cycle, innings, over_no)
);
CREATE TABLE IF NOT EXISTS chat_messages (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  match_id VARCHAR(40) NOT NULL,
  user_id BIGINT NOT NULL,
  name VARCHAR(60) NOT NULL,
  text VARCHAR(300) NOT NULL,
  ts BIGINT NOT NULL,
  INDEX idx_chat (match_id, id)
);
CREATE TABLE IF NOT EXISTS summaries (
  match_id VARCHAR(40) NOT NULL,
  cycle INT NOT NULL,
  innings INT NOT NULL,
  text VARCHAR(1500) NOT NULL,
  PRIMARY KEY (match_id, cycle, innings)
);
