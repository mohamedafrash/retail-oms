rootProject.name = "retail-oms"

// Include all service modules
include(
    "shared:common",
    "shared:events",
    "services:product-catalog",
    "services:user-service", 
    "services:order-service",
    "services:payment-service",
    "services:notification-service",
    "infrastructure:api-gateway"
)