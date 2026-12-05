-- Connect to orderdb. A JOIN verifies that persisted order lines belong to the order.
SELECT o.id,
       o.customer_id,
       o.status,
       g.game_id,
       g.quantity,
       g.price_at_purchase,
       g.quantity * g.price_at_purchase AS line_total
FROM orders o
JOIN list_of_games g ON g.order_id = o.id
WHERE o.id = 1
ORDER BY g.id;

-- The calculated total should equal the amount stored on each order.
SELECT o.id,
       o.total_amount,
       SUM(g.quantity * g.price_at_purchase) AS calculated_total
FROM orders o
JOIN list_of_games g ON g.order_id = o.id
GROUP BY o.id, o.total_amount
HAVING o.total_amount <> SUM(g.quantity * g.price_at_purchase);

-- Orders waiting for acknowledgement from Kafka.
SELECT id, status, payment_id, payment_event_published
FROM orders
WHERE status = 'PAID' AND NOT payment_event_published;

-- Run separately in paymentdb:
-- SELECT order_id, COUNT(*) FROM payments GROUP BY order_id HAVING COUNT(*) > 1;

-- Run separately in deliverydb:
-- SELECT order_id, courier_name, eta_minutes, assigned_event_published FROM deliveries;
