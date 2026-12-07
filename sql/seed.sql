INSERT INTO customer (name, email, phone) VALUES
 ('Asha Verma',   'asha@example.com',   '9000000001'),
 ('Rohan Mehta',  'rohan@example.com',  '9000000002'),
 ('Priya Nair',   'priya@example.com',  '9000000003'),
 ('Karan Singh',  'karan@example.com',  '9000000004'),
 ('Neha Kulkarni','neha@example.com',   '9000000005');

INSERT INTO account (account_id, customer_id, balance, status) VALUES
 ('ACC1001', 1, 10000.00, 'ACTIVE'),
 ('ACC1002', 1,  5000.00, 'ACTIVE'),
 ('ACC2001', 2, 25000.00, 'ACTIVE'),
 ('ACC2002', 3, 15000.00, 'ACTIVE'),
 ('ACC3001', 4,  8000.00, 'INACTIVE'),
 ('ACC3002', 5,     0.00, 'ACTIVE');