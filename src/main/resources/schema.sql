CREATE TABLE IF NOT EXISTS assets (
 id BIGINT PRIMARY KEY, name VARCHAR(80) NOT NULL, category VARCHAR(30) NOT NULL
);
CREATE TABLE IF NOT EXISTS loans (
 id UUID PRIMARY KEY, asset_id BIGINT NOT NULL REFERENCES assets(id),
 borrower VARCHAR(80) NOT NULL, due_date DATE NOT NULL,
 borrowed_at TIMESTAMP WITH TIME ZONE NOT NULL, returned_at TIMESTAMP WITH TIME ZONE,
 return_request UUID
);
CREATE TABLE IF NOT EXISTS active_loans (
 asset_id BIGINT PRIMARY KEY REFERENCES assets(id), loan_id UUID UNIQUE NOT NULL REFERENCES loans(id)
);
CREATE INDEX IF NOT EXISTS loans_asset ON loans(asset_id, borrowed_at);
INSERT INTO assets(id,name,category) SELECT 1,'Sony ZV demo camera','Camera' WHERE NOT EXISTS (SELECT 1 FROM assets WHERE id=1);
INSERT INTO assets(id,name,category) SELECT 2,'Rode demo microphone','Audio' WHERE NOT EXISTS (SELECT 1 FROM assets WHERE id=2);
INSERT INTO assets(id,name,category) SELECT 3,'Portable demo projector','Presentation' WHERE NOT EXISTS (SELECT 1 FROM assets WHERE id=3);
INSERT INTO assets(id,name,category) SELECT 4,'Wacom demo tablet','Creative' WHERE NOT EXISTS (SELECT 1 FROM assets WHERE id=4);
