SELECT 'CREATE DATABASE gamesdb' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'gamesdb')\gexec
SELECT 'CREATE DATABASE orderdb' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'orderdb')\gexec
SELECT 'CREATE DATABASE paymentdb' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'paymentdb')\gexec
SELECT 'CREATE DATABASE deliverydb' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'deliverydb')\gexec
