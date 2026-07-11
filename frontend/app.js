const USER_ID = "user_github_demo";
const API_BASE_URL = "http://localhost:8080/api";

document.getElementById('user-id-display').innerText = USER_ID;

function trackClick(category) {
    const payload = {
        userId: USER_ID,
        category: category
    };

    fetch(`${API_BASE_URL}/telemetry`, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify(payload)
    })
    .then(response => response.json())
    .then(data => {
        console.log('Telemetry updated successfully:', data);
        fetchRecommendations();
    })
    .catch(error => console.error('Error sending telemetry:', error));
}

function fetchRecommendations() {
    fetch(`${API_BASE_URL}/recommendations?userId=${USER_ID}`)
        .then(response => response.json())
        .then(products => {
            const container = document.getElementById('recommendations-container');
            container.innerHTML = '';

            if (products.length === 0) {
                container.innerHTML = '<div class="col-12 text-muted text-center">No personalized items found yet.</div>';
                return;
            }

            products.forEach(product => {
                const productHtml = `
                    <div class="col-md-4 mb-3">
                        <div class="card bg-white shadow-sm h-100">
                            <div class="card-body">
                                <span class="badge bg-secondary mb-2">${product.category}</span>
                                <h5 class="card-title">${product.name}</h5>
                                <p class="card-text text-success">$${product.price.toFixed(2)}</p>
                            </div>
                        </div>
                    </div>
                `;
                container.innerHTML += productHtml;
            });
        })
        .catch(error => {
            console.log('Error fetching recommendations:', error);
        });
}

window.onload = fetchRecommendations;
