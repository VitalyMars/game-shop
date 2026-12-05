param(
    [string]$GameUrl = 'http://localhost:8081',
    [string]$OrderUrl = 'http://localhost:8082',
    [string]$PaymentUrl = 'http://localhost:8083',
    [string]$DeliveryUrl = 'http://localhost:8084'
)

$ErrorActionPreference = 'Stop'

function Wait-Healthy([string]$BaseUrl) {
    $deadline = [DateTime]::UtcNow.AddSeconds(120)
    while ([DateTime]::UtcNow -lt $deadline) {
        try {
            $health = Invoke-RestMethod "$BaseUrl/actuator/health" -TimeoutSec 3
            if ($health.status -eq 'UP') { return }
        } catch { }
        Start-Sleep -Seconds 1
    }
    throw "Service did not become healthy: $BaseUrl"
}

function Post-Json([string]$Url, $Value) {
    $json = $Value | ConvertTo-Json -Depth 6
    Invoke-RestMethod $Url -Method Post -ContentType 'application/json; charset=utf-8' -Body ([Text.Encoding]::UTF8.GetBytes($json)) -TimeoutSec 20
}

foreach ($url in @($GameUrl, $PaymentUrl, $OrderUrl, $DeliveryUrl)) {
    Wait-Healthy $url
}

$catalog = Invoke-RestMethod "$GameUrl/games"
if ($catalog.Count -lt 2) { throw 'At least two catalog games are required' }
$request = @{
    customerId = 1
    address = 'Kazan, demo address'
    games = @(
        @{ gameId = $catalog[0].id; quantity = 2 }
        @{ gameId = $catalog[1].id; quantity = 1 }
    )
}
$expectedTotal = [decimal]$catalog[0].price * 2 + [decimal]$catalog[1].price
$order = Post-Json "$OrderUrl/orders" $request
if ([decimal]$order.totalAmount -ne $expectedTotal) { throw 'Order total does not match the catalog' }

$payment = @{ orderId = $order.id; paymentMethod = 'CARD' }
$paid = Post-Json "$OrderUrl/orders/pay" $payment
if ($paid.orderStatus -ne 'PAID') { throw 'Card payment did not succeed' }
$repeat = Post-Json "$OrderUrl/orders/pay" $payment
if ($repeat.id -ne $order.id -or $repeat.orderStatus -notin @('PAID', 'DELIVERY_ASSIGNED')) {
    throw 'Repeated payment changed the order unexpectedly'
}

$deadline = [DateTime]::UtcNow.AddSeconds(30)
do {
    $assigned = Invoke-RestMethod "$OrderUrl/orders/$($order.id)" -TimeoutSec 5
    if ($assigned.orderStatus -eq 'DELIVERY_ASSIGNED') { break }
    Start-Sleep -Milliseconds 500
} while ([DateTime]::UtcNow -lt $deadline)
if ($assigned.orderStatus -ne 'DELIVERY_ASSIGNED' -or -not $assigned.courierName) {
    throw 'Kafka flow did not assign a courier'
}

$declinedOrder = Post-Json "$OrderUrl/orders" $request
$declined = Post-Json "$OrderUrl/orders/pay" @{ orderId = $declinedOrder.id; paymentMethod = 'QR' }
if ($declined.orderStatus -ne 'PAYMENT_FAILED') { throw 'Demo QR payment should be declined' }
Start-Sleep -Seconds 3
$declined = Invoke-RestMethod "$OrderUrl/orders/$($declinedOrder.id)" -TimeoutSec 5
if ($declined.orderStatus -ne 'PAYMENT_FAILED' -or $declined.courierName) {
    throw 'A declined payment must not receive delivery'
}

[pscustomobject]@{
    PaidOrderId = $order.id
    Total = $assigned.totalAmount
    Status = $assigned.orderStatus
    Courier = $assigned.courierName
    DeclinedOrderId = $declined.id
    DeclinedStatus = $declined.orderStatus
}
