let currentUser = null;
let branchesCache = [];
let categoriesCache = [];
let modalInstance = null;
let rideHistoryCache = [];
let fleetVehiclesCache = [];

document.addEventListener('DOMContentLoaded', async () => {
    modalInstance = new bootstrap.Modal(document.getElementById('appModal'));
    try {
        const me = await api('/api/auth/me');
        if (me && me.id) {
            currentUser = me;
            await enterDashboard();
        }
    } catch (_) {
        // Not logged in yet; stay on Auth View
    }
});

async function api(url, method = 'GET', body = null) {
    const opts = { method, credentials: 'same-origin', headers: {} };
    if (body !== null) {
        opts.headers['Content-Type'] = 'application/json';
        opts.body = JSON.stringify(body);
    }
    const res = await fetch(url, opts);
    const text = await res.text();
    let data = null;
    try { data = text ? JSON.parse(text) : null; } catch { data = text; }
    if (!res.ok) {
        throw new Error((data && data.error) ? data.error : `Request failed (${res.status})`);
    }
    return data;
}

function showToast(msg, type = 'success') {
    const area = document.getElementById('toastArea');
    const id = 't_' + Date.now();
    const bg = type === 'danger' ? 'bg-danger' : (type === 'warning' ? 'bg-warning text-dark' : 'bg-success');
    area.insertAdjacentHTML('beforeend', `
        <div id="${id}" class="toast show align-items-center text-white ${bg} border-0 mb-2 shadow" role="alert">
            <div class="d-flex">
                <div class="toast-body fw-semibold">${escapeHtml(msg)}</div>
                <button type="button" class="btn-close btn-close-white me-2 m-auto" onclick="document.getElementById('${id}')?.remove()"></button>
            </div>
        </div>`);
    setTimeout(() => document.getElementById(id)?.remove(), 4500);
}

function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str).replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
}

function quickFill(email, pass) {
    switchAuthTab('login');
    document.getElementById('loginEmail').value = email;
    document.getElementById('loginPassword').value = pass;
}

function switchAuthTab(tab) {
    document.getElementById('loginForm').classList.toggle('d-none', tab !== 'login');
    document.getElementById('signupForm').classList.toggle('d-none', tab !== 'signup');
    document.getElementById('loginTabBtn').classList.toggle('active', tab === 'login');
    document.getElementById('signupTabBtn').classList.toggle('active', tab === 'signup');
}

async function handleLogin(e) {
    e.preventDefault();
    try {
        currentUser = await api('/api/auth/login', 'POST', {
            email: document.getElementById('loginEmail').value,
            password: document.getElementById('loginPassword').value
        });
        showToast(`Welcome, ${currentUser.fullName} (${currentUser.role})`);
        await enterDashboard();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function handleSignup(e) {
    e.preventDefault();
    const docError = validateDocumentNumbers(document.getElementById('suCnic').value, document.getElementById('suLicense').value);
    if (docError) return showToast(docError, 'danger');
    try {
        currentUser = await api('/api/auth/signup', 'POST', {
            fullName: document.getElementById('suName').value,
            phone: document.getElementById('suPhone').value,
            email: document.getElementById('suEmail').value,
            password: document.getElementById('suPassword').value,
            cnic: document.getElementById('suCnic').value,
            licenseNumber: document.getElementById('suLicense').value,
            dateOfBirth: document.getElementById('suDob').value,
            licenseExpiryDate: document.getElementById('suLicExp').value
        });
        showToast('Account registered! Please upload CNIC & License for verification.');
        await enterDashboard();
    } catch (err) {
        showToast(err.message, 'danger');
    }
}

async function handleLogout() {
    try { await api('/api/auth/logout', 'POST'); } catch (_) {}
    currentUser = null;
    document.getElementById('appShell').classList.add('d-none');
    document.getElementById('authView').classList.remove('d-none');
    document.getElementById('dashboardContent').innerHTML = '';
    showToast('Logged out successfully.');
}

async function enterDashboard() {
    branchesCache = await api('/api/admin/branches');
    categoriesCache = await api('/api/admin/categories');
    document.getElementById('authView').classList.add('d-none');
    document.getElementById('appShell').classList.remove('d-none');
    document.getElementById('navUserName').textContent = currentUser.fullName;
    document.getElementById('navUserRole').textContent = currentUser.role.replace('_', ' ');

    switch (currentUser.role) {
        case 'CUSTOMER': return renderCustomerDashboard();
        case 'BRANCH_STAFF': return renderStaffDashboard();
        case 'DRIVER': return renderDriverDashboard();
        case 'FLEET_MANAGER': return renderFleetManagerDashboard();
        case 'ADMIN': return renderAdminDashboard();
    }
}

function statusBadge(status) {
    const s = (status || '').toUpperCase();
    let cls = 'bg-secondary';
    if (['AVAILABLE','APPROVED','COMPLETED','RESOLVED','PAID'].includes(s)) cls = 'bg-success';
    else if (['BOOKED','PENDING','ASSIGNED','SCHEDULED','OPEN'].includes(s)) cls = 'bg-warning text-dark';
    else if (['RENTED','PICKED_UP','IN_PROGRESS','EN_ROUTE'].includes(s)) cls = 'bg-primary';
    else if (['UNDER MAINTENANCE','REJECTED','CANCELLED'].includes(s)) cls = 'bg-danger';
    return `<span class="badge ${cls}">${escapeHtml(status)}</span>`;
}

function todayStr(offsetDays = 0) {
    const d = new Date(); d.setDate(d.getDate() + offsetDays);
    return d.toISOString().split('T')[0];
}

// ---------- Identity document formats (must mirror CnicFormat / LicenseNumberFormat on the server) ----------
const CNIC_REGEX = /^[1-8]\d{4}-\d{7}-\d$/;          // 12345-1234567-1 (13 digits)
const LICENSE_REGEX = /^DL-[A-Z]{3}-\d{4,6}$/;        // DL-PES-12345
const SELF_DRIVE_MIN_AGE = 21;

/** Auto-inserts the dashes while typing a CNIC: XXXXX-XXXXXXX-X */
function formatCnicInput(el) {
    const d = el.value.replace(/\D/g, '').slice(0, 13);
    let out = d.slice(0, 5);
    if (d.length > 5) out += '-' + d.slice(5, 12);
    if (d.length > 12) out += '-' + d.slice(12);
    el.value = out;
}

/** Auto-formats a licence number while typing: DL-XXX-NNNNN */
function formatLicenseInput(el) {
    const c = el.value.toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 11);
    el.value = [c.slice(0, 2), c.slice(2, 5), c.slice(5, 11)].filter(Boolean).join('-');
}

/** Returns an error message, or null when both document numbers are well-formed. */
function validateDocumentNumbers(cnic, license) {
    if (!CNIC_REGEX.test(cnic)) return 'CNIC must be 13 digits in the format 12345-1234567-1.';
    if (!LICENSE_REGEX.test(license)) return 'Licence number must look like DL-PES-12345.';
    return null;
}

/** Mirrors SelfDriveEligibilityPolicy; the server remains the authority. Returns a reason or null. */
function selfDriveBlockReason(startStr, endStr) {
    const u = currentUser;
    if (!u || !u.dateOfBirth) return 'your date of birth is missing from your profile.';
    const dob = new Date(u.dateOfBirth), start = new Date(startStr);
    let age = start.getFullYear() - dob.getFullYear();
    const m = start.getMonth() - dob.getMonth();
    if (m < 0 || (m === 0 && start.getDate() < dob.getDate())) age--;
    if (age < SELF_DRIVE_MIN_AGE) return `customers under ${SELF_DRIVE_MIN_AGE} cannot rent a self-drive vehicle.`;
    if (!u.licenseExpiryDate) return 'no driving licence expiry date on your profile.';
    if (u.licenseExpiryDate < todayStr(0)) return `your driving licence expired on ${u.licenseExpiryDate}.`;
    if (endStr && u.licenseExpiryDate < endStr) return `your licence expires on ${u.licenseExpiryDate}, before the rental ends.`;
    return null;
}

function money(v) { return '$' + Number(v || 0).toFixed(2); }

// =========================================================================
// 1. CUSTOMER DASHBOARD
// =========================================================================
async function renderCustomerDashboard() {
    currentUser = await api('/api/auth/me');
    const [bookings, notifications, feedback, rideHistory] = await Promise.all([
        api('/api/bookings/my'),
        api('/api/notifications/my'),
        api('/api/feedback/my'),
        api('/api/bookings/my/history')
    ]);
    rideHistoryCache = rideHistory;

    const cities = [...new Set(branchesCache.map(b => b.city))];
    const unread = notifications.filter(n => !n.readFlag).length;

    document.getElementById('dashboardContent').innerHTML = `
        <div class="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
            <div>
                <h3 class="fw-bold mb-0">Customer Portal</h3>
                <small class="text-muted">Verification: ${statusBadge(currentUser.verificationStatus)} ${currentUser.blacklisted ? '<span class="badge bg-danger ms-1">BLACKLISTED</span>' : ''}</small>
                ${currentUser.verificationStatus === 'PENDING' ? '<div class="small text-warning fw-semibold mt-1"><i class="bi bi-hourglass-split me-1"></i>Your account is awaiting Branch Staff approval. Upload your CNIC & License if you have not already.</div>' : ''}
            </div>
            <ul class="nav nav-pills" id="custTabs">
                <li class="nav-item"><button class="nav-link active" data-bs-toggle="pill" data-bs-target="#cSearch">Search & Book</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#cBookings">My Bookings (${bookings.length})</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#cHistory">Bills & Ride History (${rideHistory.length})</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#cVerify">CNIC & License</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#cNotif">Alerts (${unread})</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#cFeedback">Ratings & Complaints</button></li>
            </ul>
        </div>

        <div class="tab-content">
            <!-- Search & Book -->
            <div class="tab-pane fade show active" id="cSearch">
                <div class="card border-0 shadow-sm p-3 mb-4">
                    <div class="row g-2 align-items-end">
                        <div class="col-md-2"><label class="form-label small fw-semibold">City</label>
                            <select id="sCity" class="form-select form-select-sm"><option value="">All Cities</option>${cities.map(c=>`<option>${c}</option>`).join('')}</select></div>
                        <div class="col-md-2"><label class="form-label small fw-semibold">Branch</label>
                            <select id="sBranch" class="form-select form-select-sm"><option value="">All Branches</option>${branchesCache.map(b=>`<option value="${b.id}">${b.name}</option>`).join('')}</select></div>
                        <div class="col-md-2"><label class="form-label small fw-semibold">Start Date</label>
                            <input type="date" id="sStart" class="form-control form-control-sm" value="${todayStr(0)}"></div>
                        <div class="col-md-2"><label class="form-label small fw-semibold">End Date</label>
                            <input type="date" id="sEnd" class="form-control form-control-sm" value="${todayStr(2)}"></div>
                        <div class="col-md-2"><label class="form-label small fw-semibold">Category</label>
                            <select id="sCat" class="form-select form-select-sm"><option value="">All</option>${categoriesCache.map(c=>`<option>${c.name}</option>`).join('')}</select></div>
                        <div class="col-md-1"><label class="form-label small fw-semibold">Max $</label>
                            <input type="number" id="sMaxPrice" class="form-control form-control-sm" placeholder="250"></div>
                        <div class="col-md-1"><button class="btn btn-primary btn-sm w-100" onclick="searchVehicles()"><i class="bi bi-search"></i></button></div>
                    </div>
                </div>
                <div id="searchResults" class="row g-3"></div>
            </div>

            <!-- My Bookings -->
            <div class="tab-pane fade" id="cBookings">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">My Reservations & Rentals</h5>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle small">
                            <thead class="table-light"><tr><th>Code</th><th>Vehicle</th><th>Dates</th><th>Mode / Branches</th><th>Deposit</th><th>Status</th><th>Actions</th></tr></thead>
                            <tbody>
                                ${bookings.map(b => `<tr>
                                    <td class="fw-bold">${b.bookingCode}</td>
                                    <td>${escapeHtml(b.vehicle.makeModel)}<br><span class="text-muted">${b.vehicle.numberPlate}</span></td>
                                    <td>${b.startDate} to ${b.endDate}</td>
                                    <td>${b.selfDriving ? 'Self-Drive' : 'With Driver (' + (b.driver ? b.driver.fullName : 'Pending') + ')'}<br>
                                        <span class="text-muted">${b.pickupBranch.name} → ${b.returnBranch.name}</span></td>
                                    <td>$${b.securityDeposit.toFixed(2)}<br><span class="text-muted">${b.depositTransactionId || ''}</span></td>
                                    <td>${statusBadge(b.status)}<br><small class="text-muted">${b.agreementAccepted ? 'Agreement Signed' : 'Agreement Pending'}</small></td>
                                    <td>
                                        <button class="btn btn-outline-primary btn-sm mb-1" onclick="viewAgreement(${b.id}, ${b.agreementAccepted})">Agreement</button>
                                        ${b.status === 'BOOKED' ? `<button class="btn btn-outline-danger btn-sm mb-1" onclick="cancelBooking(${b.id})">Cancel</button>` : ''}
                                        ${b.status === 'COMPLETED' ? `<button class="btn btn-success btn-sm mb-1" onclick="viewInvoice(${b.id})">Invoice</button>` : ''}
                                    </td>
                                </tr>`).join('') || '<tr><td colspan="7" class="text-center text-muted">No bookings yet.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>

            <!-- Billing & Ride History -->
            <div class="tab-pane fade" id="cHistory">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-1">Billing & Ride History</h5>
                    <p class="small text-muted">Every bill issued by our staff when you returned a vehicle is kept here permanently, together with the details of that ride.</p>
                    <div class="table-responsive">
                        <table class="table table-hover align-middle small">
                            <thead class="table-light"><tr><th>Bill</th><th>Ride</th><th>Route</th><th>Distance</th><th>Total Bill</th><th>Settlement</th><th></th></tr></thead>
                            <tbody>
                                ${rideHistory.map((r, i) => `<tr>
                                    <td class="fw-bold">${escapeHtml(r.invoiceNumber)}<br><span class="text-muted fw-normal">${r.issuedAt ? new Date(r.issuedAt).toLocaleString() : ''}</span></td>
                                    <td>${escapeHtml(r.vehicle)} <span class="text-muted">(${escapeHtml(r.numberPlate)})</span><br>
                                        <span class="text-muted">${r.startDate} to ${r.endDate} • ${r.selfDriving ? 'Self-Drive' : 'Driver: ' + escapeHtml(r.driverName || 'N/A')}</span></td>
                                    <td>${escapeHtml(r.pickupBranch)} → ${escapeHtml(r.returnBranch)}</td>
                                    <td>${r.distanceKm !== null && r.distanceKm !== undefined ? Number(r.distanceKm).toFixed(0) + ' km' : '-'}</td>
                                    <td class="fw-bold">${money(r.totalBill)}</td>
                                    <td>${r.refundAmount > 0 ? '<span class="text-success">Refunded ' + money(r.refundAmount) + '</span>' : 'Paid balance ' + money(r.balanceDue)}</td>
                                    <td><button class="btn btn-success btn-sm" onclick="viewRideBill(${i})">View Bill</button></td>
                                </tr>`).join('') || '<tr><td colspan="7" class="text-center text-muted">No bills yet. Your bill appears here after you return a vehicle.</td></tr>'}
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>

            <!-- Verification -->
            <div class="tab-pane fade" id="cVerify">
                <div class="card border-0 shadow-sm p-4" style="max-width:650px;">
                    <h5 class="fw-bold mb-2">Customer Verification (CNIC & Driving License)</h5>
                    <p class="small text-muted">Current Status: ${statusBadge(currentUser.verificationStatus)}. Customers under 21 or with an expired license cannot rent self-drive.</p>
                    <form onsubmit="submitVerification(event)">
                        <div class="row g-3">
                            <div class="col-md-6"><label class="form-label small fw-semibold">CNIC Number</label>
                                <input id="vCnic" class="form-control" value="${escapeHtml(currentUser.cnic || '')}" placeholder="12345-1234567-1" maxlength="15" inputmode="numeric" oninput="formatCnicInput(this)" required>
                                <div class="form-text">13 digits, dashes added automatically.</div></div>
                            <div class="col-md-6"><label class="form-label small fw-semibold">License Number</label>
                                <input id="vLic" class="form-control" value="${escapeHtml(currentUser.licenseNumber || '')}" placeholder="DL-PES-12345" maxlength="13" oninput="formatLicenseInput(this)" required>
                                <div class="form-text">Format: DL-CITY-NUMBER.</div></div>
                            <div class="col-md-6"><label class="form-label small fw-semibold">Date of Birth</label>
                                <input type="date" id="vDob" class="form-control" value="${currentUser.dateOfBirth || ''}" required></div>
                            <div class="col-md-6"><label class="form-label small fw-semibold">License Expiry Date</label>
                                <input type="date" id="vLicExp" class="form-control" value="${currentUser.licenseExpiryDate || ''}" required></div>
                            <div class="col-md-6"><label class="form-label small fw-semibold">Upload CNIC Photo</label>
                                <input type="file" id="vCnicFile" class="form-control"></div>
                            <div class="col-md-6"><label class="form-label small fw-semibold">Upload License Photo</label>
                                <input type="file" id="vLicFile" class="form-control"></div>
                        </div>
                        <button class="btn btn-primary mt-3">Submit Documents for Branch Staff Review</button>
                    </form>
                </div>
            </div>

            <!-- Notifications -->
            <div class="tab-pane fade" id="cNotif">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">In-App Notifications</h5>
                    ${notifications.map(n => `
                        <div class="alert ${n.readFlag ? 'alert-light border' : 'alert-info'} d-flex justify-content-between align-items-center mb-2">
                            <div><strong>[${escapeHtml(n.type)}]</strong> ${escapeHtml(n.message)}</div>
                            ${!n.readFlag ? `<button class="btn btn-sm btn-outline-primary" onclick="markNotifRead(${n.id})">Mark Read</button>` : '<span class="badge bg-secondary">Read</span>'}
                        </div>`).join('') || '<p class="text-muted">No alerts yet.</p>'}
                </div>
            </div>

            <!-- Feedback & Complaints -->
            <div class="tab-pane fade" id="cFeedback">
                <div class="row g-3">
                    <div class="col-md-5">
                        <div class="card border-0 shadow-sm p-3">
                            <h5 class="fw-bold mb-3">Rate a Rental or File a Complaint</h5>
                            <form onsubmit="submitFeedback(event)">
                                <div class="mb-2"><label class="form-label small fw-semibold">Type</label>
                                    <select id="fbType" class="form-select"><option value="RATING">Rental Rating</option><option value="COMPLAINT">Complaint</option></select></div>
                                <div class="mb-2"><label class="form-label small fw-semibold">Booking (Optional)</label>
                                    <select id="fbBooking" class="form-select"><option value="">General</option>${bookings.map(b=>`<option value="${b.id}">${b.bookingCode} - ${b.vehicle.makeModel}</option>`).join('')}</select></div>
                                <div class="mb-2"><label class="form-label small fw-semibold">Rating (1-5)</label>
                                    <input type="number" id="fbRating" min="1" max="5" value="5" class="form-control"></div>
                                <div class="mb-3"><label class="form-label small fw-semibold">Comments</label>
                                    <textarea id="fbComments" class="form-control" rows="3" required></textarea></div>
                                <button class="btn btn-primary w-100">Submit</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-7">
                        <div class="card border-0 shadow-sm p-3">
                            <h5 class="fw-bold mb-3">My Ratings & Complaints</h5>
                            <table class="table table-sm"><thead><tr><th>Type</th><th>Rating</th><th>Comments</th><th>Status / Resolution</th></tr></thead>
                                <tbody>${feedback.map(f=>`<tr><td>${f.entryType}</td><td>${f.rating || '-'}</td><td>${escapeHtml(f.comments)}</td><td>${statusBadge(f.status)}<br><small>${escapeHtml(f.resolutionNotes || '')}</small></td></tr>`).join('') || '<tr><td colspan="4" class="text-muted">None submitted.</td></tr>'}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
    searchVehicles();
}

async function searchVehicles() {
    const params = new URLSearchParams();
    const city = document.getElementById('sCity').value;
    const branchId = document.getElementById('sBranch').value;
    const startDate = document.getElementById('sStart').value;
    const endDate = document.getElementById('sEnd').value;
    const category = document.getElementById('sCat').value;
    const maxPrice = document.getElementById('sMaxPrice').value;
    if (city) params.append('city', city);
    if (branchId) params.append('branchId', branchId);
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);
    if (category) params.append('category', category);
    if (maxPrice) params.append('maxPrice', maxPrice);

    const vehicles = await api('/api/fleet/search?' + params.toString());
    const box = document.getElementById('searchResults');
    if (!vehicles.length) {
        box.innerHTML = '<div class="col-12"><div class="alert alert-warning">No vehicles available for the selected filters & dates.</div></div>';
        return;
    }
    box.innerHTML = vehicles.map(v => `
        <div class="col-md-4">
            <div class="card border-0 shadow-sm vehicle-card h-100">
                <img src="${escapeHtml(v.photoUrl || 'https://images.unsplash.com/photo-1549317661-bd32c8ce0db2?w=400')}" class="card-img-top" alt="car">
                <div class="card-body d-flex flex-column">
                    <div class="d-flex justify-content-between align-items-start mb-1">
                        <h6 class="fw-bold mb-0">${escapeHtml(v.makeModel)}</h6>
                        <span class="badge bg-primary">$${v.dailyRate}/day</span>
                    </div>
                    <small class="text-muted mb-2">${v.category.name} • ${v.transmission} • ${v.branch.name} (${v.branch.city})</small>
                    <small class="mb-2">${v.category.selfDriveAllowed ? '<span class="text-success">Self-Drive & Driver</span>' : '<span class="text-danger fw-semibold">Driver Only (LSP Luxury Policy)</span>'}</small>
                    <small class="text-muted mb-3">Security Deposit: $${v.category.securityDeposit}</small>
                    <button class="btn btn-primary btn-sm mt-auto" onclick="openBookingModal(${v.id}, '${escapeHtml(v.makeModel)}', ${v.branch.id}, ${v.category.selfDriveAllowed}, ${v.category.securityDeposit})">
                        Book Vehicle & Pay Deposit
                    </button>
                </div>
            </div>
        </div>
    `).join('');
}

function openBookingModal(vehicleId, makeModel, pickupBranchId, selfDriveAllowed, deposit) {
    const start = document.getElementById('sStart').value || todayStr(0);
    const end = document.getElementById('sEnd').value || todayStr(2);
    document.getElementById('appModalTitle').textContent = `Book ${makeModel}`;
    document.getElementById('appModalBody').innerHTML = `
        <form id="bookForm" onsubmit="confirmBooking(event, ${vehicleId})">
            <div class="row g-3">
                <div class="col-md-6"><label class="form-label small fw-semibold">Start Date</label><input type="date" id="bStart" class="form-control" value="${start}" min="${todayStr(0)}" onchange="refreshSelfDriveEligibility(${selfDriveAllowed})" required></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">End Date</label><input type="date" id="bEnd" class="form-control" value="${end}" min="${todayStr(0)}" onchange="refreshSelfDriveEligibility(${selfDriveAllowed})" required></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Return Branch (Different branch = +$35 fee)</label>
                    <select id="bReturnBranch" class="form-select">${branchesCache.map(b=>`<option value="${b.id}" ${b.id===pickupBranchId?'selected':''}>${b.name} (${b.city})</option>`).join('')}</select></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Rental Mode</label>
                    <select id="bMode" class="form-select">
                        <option value="true" ${!selfDriveAllowed ? '' : 'selected'}>Self-Drive ${!selfDriveAllowed ? '(Test LSP Rejection)' : ''}</option>
                        <option value="false" ${!selfDriveAllowed ? 'selected' : ''}>With Driver (Chauffeur)</option>
                    </select></div>
                <div class="col-12 d-none" id="bSelfWarn"></div>
                <div class="col-12">
                    <div class="alert alert-info small mb-0">
                        <i class="bi bi-credit-card me-1"></i>Simulated Security Deposit Payment: <strong>$${deposit.toFixed(2)}</strong> will be authorized upon confirmation.
                    </div>
                </div>
            </div>
            <button type="submit" class="btn btn-success w-100 mt-3">Confirm Booking & Pay $${deposit.toFixed(2)} Deposit</button>
        </form>`;
    document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
    refreshSelfDriveEligibility(selfDriveAllowed);
    modalInstance.show();
}

/** Disables the Self-Drive option (and explains why) when the customer is under 21 or the licence is expired. */
function refreshSelfDriveEligibility(selfDriveAllowed) {
    const mode = document.getElementById('bMode');
    const warn = document.getElementById('bSelfWarn');
    if (!mode || !warn) return;
    const reason = selfDriveBlockReason(document.getElementById('bStart').value, document.getElementById('bEnd').value);
    const selfOption = mode.querySelector('option[value="true"]');
    selfOption.disabled = !!reason;
    if (reason) {
        mode.value = 'false';
        warn.innerHTML = `<div class="alert alert-warning small mb-0"><i class="bi bi-exclamation-triangle-fill me-1"></i><strong>Self-drive unavailable:</strong> ${escapeHtml(reason)} You can still book <strong>With Driver</strong>.</div>`;
        warn.classList.remove('d-none');
    } else {
        warn.classList.add('d-none');
    }
}

async function confirmBooking(e, vehicleId) {
    e.preventDefault();
    try {
        await api('/api/bookings', 'POST', {
            vehicleId,
            returnBranchId: document.getElementById('bReturnBranch').value,
            startDate: document.getElementById('bStart').value,
            endDate: document.getElementById('bEnd').value,
            selfDriving: document.getElementById('bMode').value === 'true'
        });
        modalInstance.hide();
        showToast('Booking confirmed & security deposit paid!');
        renderCustomerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function viewAgreement(bookingId, accepted) {
    try {
        const agr = await api(`/api/bookings/${bookingId}/agreement`);
        document.getElementById('appModalTitle').textContent = `Digital Rental Agreement (${agr.agreementNumber})`;
        document.getElementById('appModalBody').innerHTML = `
            <p>${escapeHtml(agr.termsText)}</p>
            <div class="small text-muted">Status: ${agr.acceptedByCustomer ? '<span class="badge bg-success">Accepted on ' + agr.acceptedAt + '</span>' : '<span class="badge bg-warning text-dark">Pending Customer Acceptance</span>'}</div>`;
        document.getElementById('appModalFooter').innerHTML = `
            ${(!accepted && currentUser.role === 'CUSTOMER') ? `<button class="btn btn-success" onclick="acceptAgreement(${bookingId})">Accept Digital Agreement</button>` : ''}
            <button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>`;
        modalInstance.show();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function acceptAgreement(bookingId) {
    try {
        await api(`/api/bookings/${bookingId}/accept-agreement`, 'POST');
        modalInstance.hide();
        showToast('Digital agreement accepted! Ready for pickup.');
        renderCustomerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function cancelBooking(bookingId) {
    try {
        await api(`/api/bookings/${bookingId}/cancel`, 'POST');
        showToast('Booking cancelled and security deposit refunded.');
        if (currentUser.role === 'CUSTOMER') renderCustomerDashboard(); else renderStaffDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function viewInvoice(bookingId) {
    try {
        const inv = await api(`/api/bookings/${bookingId}/invoice`);
        document.getElementById('appModalTitle').textContent = `Invoice ${inv.invoiceNumber}`;
        document.getElementById('appModalBody').innerHTML = `<pre class="invoice-pre">${escapeHtml(inv.breakdownText)}</pre>`;
        document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
        modalInstance.show();
    } catch (err) { showToast(err.message, 'danger'); }
}

function viewRideBill(index) {
    const r = rideHistoryCache[index];
    if (!r) return;
    const row = (label, value) => `<div class="col-6 col-md-4"><div class="text-muted small">${label}</div><div class="fw-semibold">${value}</div></div>`;
    document.getElementById('appModalTitle').textContent = `Bill ${r.invoiceNumber} • Booking ${r.bookingCode}`;
    document.getElementById('appModalBody').innerHTML = `
        <h6 class="fw-bold">Ride Details</h6>
        <div class="row g-3 mb-3">
            ${row('Vehicle', escapeHtml(r.vehicle) + ' (' + escapeHtml(r.numberPlate) + ')')}
            ${row('Category', escapeHtml(r.category))}
            ${row('Rental Period', r.startDate + ' to ' + r.endDate)}
            ${row('Mode', r.selfDriving ? 'Self-Drive' : 'With Driver: ' + escapeHtml(r.driverName || 'N/A'))}
            ${row('Picked up at', escapeHtml(r.pickupBranch))}
            ${row('Returned to', escapeHtml(r.returnBranch))}
            ${row('Odometer', r.pickupOdometer + ' km → ' + (r.returnOdometer ?? '-') + ' km')}
            ${row('Distance Driven', r.distanceKm !== null && r.distanceKm !== undefined ? Number(r.distanceKm).toFixed(0) + ' km' : '-')}
            ${row('Fuel', r.pickupFuel + '% → ' + (r.returnFuel ?? '-') + '%')}
            ${row('Daily Rate (agreed)', money(r.dailyRate))}
            ${row('Bill Issued', r.issuedAt ? new Date(r.issuedAt).toLocaleString() : '-')}
            ${row('Return Notes', escapeHtml(r.returnNotes || '-'))}
        </div>
        <h6 class="fw-bold">Bill</h6>
        <pre class="invoice-pre">${escapeHtml(r.breakdownText)}</pre>`;
    document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
    modalInstance.show();
}

async function submitVerification(e) {
    e.preventDefault();
    const docError = validateDocumentNumbers(document.getElementById('vCnic').value, document.getElementById('vLic').value);
    if (docError) return showToast(docError, 'danger');
    try {
        const cnicFile = document.getElementById('vCnicFile').files[0]?.name || currentUser.cnicDocument || 'cnic_upload.jpg';
        const licFile = document.getElementById('vLicFile').files[0]?.name || currentUser.licenseDocument || 'license_upload.jpg';
        await api('/api/auth/verification', 'POST', {
            cnic: document.getElementById('vCnic').value,
            licenseNumber: document.getElementById('vLic').value,
            dateOfBirth: document.getElementById('vDob').value,
            licenseExpiryDate: document.getElementById('vLicExp').value,
            cnicDocument: cnicFile,
            licenseDocument: licFile
        });
        showToast('Verification documents submitted!');
        renderCustomerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function markNotifRead(id) {
    await api(`/api/notifications/${id}/read`, 'POST');
    if (currentUser.role === 'CUSTOMER') renderCustomerDashboard();
    else if (currentUser.role === 'DRIVER') renderDriverDashboard();
}

async function submitFeedback(e) {
    e.preventDefault();
    try {
        await api('/api/feedback', 'POST', {
            entryType: document.getElementById('fbType').value,
            bookingId: document.getElementById('fbBooking').value || null,
            rating: document.getElementById('fbRating').value,
            comments: document.getElementById('fbComments').value
        });
        showToast('Feedback submitted!');
        renderCustomerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

// =========================================================================
// 2. BRANCH STAFF DASHBOARD
// =========================================================================
async function renderStaffDashboard() {
    const [customers, bookings, drivers, complaints, inspections] = await Promise.all([
        api('/api/staff/customers'),
        api('/api/bookings'),
        api('/api/staff/drivers'),
        api('/api/feedback'),
        api('/api/staff/inspections')
    ]);
    const availDrivers = drivers.filter(d => d.driverAvailable);

    document.getElementById('dashboardContent').innerHTML = `
        <div class="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
            <h3 class="fw-bold mb-0">Branch Staff Operations</h3>
            <ul class="nav nav-pills">
                <li class="nav-item"><button class="nav-link active" data-bs-toggle="pill" data-bs-target="#stVerify">Customer Verification</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#stBookings">Drivers, Pickup & Return Billing</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#stInspections">Inspections & Damage (${inspections.length})</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#stComplaints">Complaints</button></li>
            </ul>
        </div>
        <div class="tab-content">
            <div class="tab-pane fade show active" id="stVerify">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">Customer CNIC & License Verification</h5>
                    <div class="table-responsive"><table class="table table-hover align-middle small">
                        <thead class="table-light"><tr><th>Customer</th><th>CNIC / License</th><th>DOB / Lic Expiry</th><th>Documents</th><th>Status</th><th>Actions</th></tr></thead>
                        <tbody>${customers.map(c => `<tr>
                            <td><strong>${escapeHtml(c.fullName)}</strong><br>${escapeHtml(c.email)}</td>
                            <td>${escapeHtml(c.cnic || '-')}<br>${escapeHtml(c.licenseNumber || '-')}</td>
                            <td>DOB: ${c.dateOfBirth || '-'}<br>Exp: ${c.licenseExpiryDate || '-'}</td>
                            <td>${escapeHtml(c.cnicDocument || 'None')}<br>${escapeHtml(c.licenseDocument || 'None')}</td>
                            <td>${statusBadge(c.verificationStatus)} ${c.blacklisted ? '<span class="badge bg-danger">BLACKLISTED</span>' : ''}</td>
                            <td>
                                <button class="btn btn-success btn-sm" onclick="verifyCustomer(${c.id},'APPROVED',false)">Approve</button>
                                <button class="btn btn-warning btn-sm" onclick="verifyCustomer(${c.id},'REJECTED',false)">Reject</button>
                                <button class="btn btn-danger btn-sm" onclick="verifyCustomer(${c.id},'REJECTED',true)">Blacklist</button>
                            </td>
                        </tr>`).join('')}</tbody>
                    </table></div>
                </div>
            </div>

            <div class="tab-pane fade" id="stBookings">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">Bookings: Assign Driver, Pickup Inspection & Return Billing</h5>
                    <div class="table-responsive"><table class="table table-hover align-middle small">
                        <thead class="table-light"><tr><th>Code</th><th>Customer & Vehicle</th><th>Dates</th><th>Driver</th><th>Status</th><th>Operations</th></tr></thead>
                        <tbody>${bookings.map(b => `<tr>
                            <td class="fw-bold">${b.bookingCode}</td>
                            <td>${escapeHtml(b.customer.fullName)}<br>${escapeHtml(b.vehicle.makeModel)} (${b.vehicle.numberPlate})</td>
                            <td>${b.startDate} → ${b.endDate}</td>
                            <td>${b.selfDriving ? 'Self-Drive' : (b.driver ? escapeHtml(b.driver.fullName) + ' (' + b.tripStatus + ')' : `
                                <div class="d-flex gap-1">
                                    <select id="drv_${b.id}" class="form-select form-select-sm">${availDrivers.map(d=>`<option value="${d.id}">${escapeHtml(d.fullName)}</option>`).join('') || '<option value="">No Drivers Free</option>'}</select>
                                    <button class="btn btn-sm btn-primary" onclick="assignDriver(${b.id})">Assign</button>
                                </div>`)}</td>
                            <td>${statusBadge(b.status)}<br><small>${b.agreementAccepted ? 'Signed' : 'Unsigned'}</small></td>
                            <td>
                                ${b.status === 'BOOKED' ? `<button class="btn btn-primary btn-sm" onclick="openPickupModal(${b.id}, ${b.vehicle.mileage})">Record Pickup</button>` : ''}
                                ${b.status === 'PICKED_UP' ? `<button class="btn btn-success btn-sm" onclick="openReturnModal(${b.id}, ${b.pickupOdometer}, ${b.pickupFuelLevel})">Return & Bill</button>` : ''}
                                ${b.status === 'COMPLETED' ? `<button class="btn btn-outline-success btn-sm" onclick="viewInvoice(${b.id})">View Invoice</button>` : ''}
                            </td>
                        </tr>`).join('') || '<tr><td colspan="6" class="text-muted text-center">No bookings yet.</td></tr>'}</tbody>
                    </table></div>
                </div>
            </div>

            <div class="tab-pane fade" id="stInspections">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">Vehicle Pickup & Return Inspections (Damage Log)</h5>
                    <div class="table-responsive"><table class="table table-sm table-hover align-middle">
                        <thead class="table-light"><tr><th>Booking</th><th>Vehicle</th><th>Type</th><th>Fuel / Odometer</th><th>Damage Reported</th><th>Damage Charge</th><th>Notes</th></tr></thead>
                        <tbody>${inspections.map(ins => `<tr>
                            <td class="fw-bold">${ins.booking ? ins.booking.bookingCode : '-'}</td>
                            <td>${ins.booking && ins.booking.vehicle ? escapeHtml(ins.booking.vehicle.makeModel) + ' (' + ins.booking.vehicle.numberPlate + ')' : '-'}</td>
                            <td><span class="badge ${ins.inspectionType === 'PICKUP' ? 'bg-primary' : 'bg-info text-dark'}">${ins.inspectionType}</span></td>
                            <td>${ins.fuelLevel}% / ${ins.odometerReading} km</td>
                            <td>${ins.damageReported ? '<span class="badge bg-danger">YES</span> ' + escapeHtml(ins.damageDescription || '') : '<span class="badge bg-success">No Damage</span>'}</td>
                            <td class="fw-bold ${ins.damageCharge > 0 ? 'text-danger' : ''}">$${Number(ins.damageCharge || 0).toFixed(2)}</td>
                            <td>${escapeHtml(ins.conditionNotes || '')}</td>
                        </tr>`).join('') || '<tr><td colspan="7" class="text-center text-muted">No inspections recorded yet.</td></tr>'}</tbody>
                    </table></div>
                </div>
            </div>

            <div class="tab-pane fade" id="stComplaints">
                <div class="card border-0 shadow-sm p-3">
                    <h5 class="fw-bold mb-3">Customer Feedback & Complaints</h5>
                    <table class="table table-sm align-middle">
                        <thead><tr><th>Customer</th><th>Type</th><th>Comments</th><th>Status</th><th>Action</th></tr></thead>
                        <tbody>${complaints.map(f => `<tr>
                            <td>${escapeHtml(f.customer.fullName)}</td>
                            <td>${f.entryType} ${f.rating ? '('+f.rating+'★)' : ''}</td>
                            <td>${escapeHtml(f.comments)}</td>
                            <td>${statusBadge(f.status)}<br><small>${escapeHtml(f.resolutionNotes || '')}</small></td>
                            <td>${f.status === 'OPEN' ? `<button class="btn btn-sm btn-success" onclick="resolveComplaint(${f.id})">Resolve</button>` : '-'}</td>
                        </tr>`).join('') || '<tr><td colspan="5" class="text-muted">No entries.</td></tr>'}</tbody>
                    </table>
                </div>
            </div>
        </div>
    `;
}

async function verifyCustomer(id, status, blacklisted) {
    try {
        await api(`/api/staff/customers/${id}/verify`, 'POST', { status, blacklisted });
        showToast(`Customer updated: ${blacklisted ? 'BLACKLISTED' : status}`);
        renderStaffDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function assignDriver(bookingId) {
    const drvId = document.getElementById(`drv_${bookingId}`).value;
    if (!drvId) return showToast('No available driver selected.', 'danger');
    try {
        await api(`/api/staff/bookings/${bookingId}/assign-driver/${drvId}`, 'POST');
        showToast('Driver assigned!');
        renderStaffDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

function openPickupModal(bookingId, currentMileage) {
    document.getElementById('appModalTitle').textContent = 'Pickup Vehicle Inspection';
    document.getElementById('appModalBody').innerHTML = `
        <form onsubmit="submitPickup(event, ${bookingId})">
            <p class="small text-muted">Inspect the vehicle before handover and log any pre-existing marks or scratches.</p>
            <div class="row g-3">
                <div class="col-md-6"><label class="form-label small fw-semibold">Fuel Level (%)</label><input type="number" id="pFuel" class="form-control" value="100" min="0" max="100" required></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Odometer (km)</label><input type="number" id="pOdo" class="form-control" value="${currentMileage}" required></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Condition Photo Ref</label><input id="pPhoto" class="form-control" value="pickup_condition.jpg"></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Condition Notes</label><input id="pNotes" class="form-control" value="Clean exterior & interior"></div>
                <div class="col-md-6">
                    <div class="form-check mt-2">
                        <input type="checkbox" id="pDmgFlag" class="form-check-input">
                        <label class="form-check-label small fw-semibold" for="pDmgFlag">Pre-existing Damage Noted?</label>
                    </div>
                </div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Pre-existing Damage Details</label><input id="pDmgDesc" class="form-control" placeholder="None"></div>
            </div>
            <button class="btn btn-primary w-100 mt-3">Complete Pickup Inspection & Mark Rented</button>
        </form>`;
    document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
    modalInstance.show();
}

async function submitPickup(e, bookingId) {
    e.preventDefault();
    try {
        await api(`/api/staff/bookings/${bookingId}/pickup`, 'POST', {
            fuelLevel: document.getElementById('pFuel').value,
            odometer: document.getElementById('pOdo').value,
            photoUrl: document.getElementById('pPhoto').value,
            notes: document.getElementById('pNotes').value,
            damageReported: document.getElementById('pDmgFlag').checked,
            damageDescription: document.getElementById('pDmgDesc').value
        });
        modalInstance.hide();
        showToast('Pickup inspection saved! Vehicle is now Rented.');
        renderStaffDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

function openReturnModal(bookingId, pickupOdo, pickupFuel) {
    document.getElementById('appModalTitle').textContent = 'Return Vehicle Inspection & Damage Billing';
    document.getElementById('appModalBody').innerHTML = `
        <form onsubmit="submitReturn(event, ${bookingId})">
            <p class="small text-muted">Pickup Odometer: <strong>${pickupOdo} km</strong> | Pickup Fuel: <strong>${pickupFuel}%</strong></p>
            <div class="row g-3">
                <div class="col-md-4"><label class="form-label small fw-semibold">Return Fuel (%)</label><input type="number" id="rFuel" class="form-control" value="${pickupFuel}" min="0" max="100" required></div>
                <div class="col-md-4"><label class="form-label small fw-semibold">Return Odometer (km)</label><input type="number" id="rOdo" class="form-control" value="${pickupOdo + 150}" required></div>
                <div class="col-md-4"><label class="form-label small fw-semibold">Late Hours</label><input type="number" id="rLate" class="form-control" value="0" min="0"></div>
                <div class="col-md-6"><label class="form-label small fw-semibold text-danger">Damage Charge Added to Customer ($)</label><input type="number" id="rDmg" class="form-control border-danger" value="0" min="0" step="0.01"></div>
                <div class="col-md-6"><label class="form-label small fw-semibold">Inspection / Damage Report Notes</label><input id="rNotes" class="form-control" value="Returned cleanly (no damage)"></div>
            </div>
            <button class="btn btn-success w-100 mt-3">Submit Return Inspection, Add Damage Charges & Generate Invoice</button>
        </form>`;
    document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
    modalInstance.show();
}

async function submitReturn(e, bookingId) {
    e.preventDefault();
    try {
        const inv = await api(`/api/staff/bookings/${bookingId}/return`, 'POST', {
            fuelLevel: document.getElementById('rFuel').value,
            odometer: document.getElementById('rOdo').value,
            lateHours: document.getElementById('rLate').value,
            damageCost: document.getElementById('rDmg').value,
            notes: document.getElementById('rNotes').value
        });
        document.getElementById('appModalTitle').textContent = `Invoice Generated: ${inv.invoiceNumber}`;
        document.getElementById('appModalBody').innerHTML = `<pre class="invoice-pre">${escapeHtml(inv.breakdownText)}</pre>`;
        showToast('Return processed & invoice generated!');
        renderStaffDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function resolveComplaint(id) {
    const notes = prompt('Enter resolution notes:', 'Issue investigated and resolved.');
    if (!notes) return;
    await api(`/api/feedback/${id}/resolve`, 'POST', { resolutionNotes: notes });
    showToast('Complaint resolved!');
    renderStaffDashboard();
}

// =========================================================================
// 3. DRIVER DASHBOARD
// =========================================================================
async function renderDriverDashboard() {
    currentUser = await api('/api/auth/me');
    const [trips, notifs] = await Promise.all([api('/api/driver/my-trips'), api('/api/notifications/my')]);
    document.getElementById('dashboardContent').innerHTML = `
        <div class="d-flex justify-content-between align-items-center mb-3">
            <h3 class="fw-bold mb-0">Driver Trip Portal</h3>
            <button class="btn ${currentUser.driverAvailable ? 'btn-success' : 'btn-warning'}" onclick="toggleDriverAvail(${!currentUser.driverAvailable})">
                Status: ${currentUser.driverAvailable ? 'Available for Trips' : 'Busy / On Duty'} (Click to Toggle)
            </button>
        </div>
        <div class="card border-0 shadow-sm p-3 mb-4">
            <h5 class="fw-bold mb-3">My Assigned Trips</h5>
            <table class="table table-hover align-middle small">
                <thead class="table-light"><tr><th>Booking</th><th>Customer</th><th>Vehicle</th><th>Dates</th><th>Trip Status</th><th>Update Status</th></tr></thead>
                <tbody>${trips.map(t => `<tr>
                    <td class="fw-bold">${t.bookingCode}</td>
                    <td>${escapeHtml(t.customer.fullName)} (${escapeHtml(t.customer.phone || '')})</td>
                    <td>${escapeHtml(t.vehicle.makeModel)} (${t.vehicle.numberPlate})</td>
                    <td>${t.startDate} → ${t.endDate}</td>
                    <td>${statusBadge(t.tripStatus)}</td>
                    <td>
                        <div class="btn-group btn-group-sm">
                            <button class="btn btn-outline-primary" onclick="updateTrip(${t.id},'EN_ROUTE')">En Route</button>
                            <button class="btn btn-outline-info" onclick="updateTrip(${t.id},'IN_PROGRESS')">In Progress</button>
                            <button class="btn btn-outline-success" onclick="updateTrip(${t.id},'COMPLETED')">Completed</button>
                        </div>
                    </td>
                </tr>`).join('') || '<tr><td colspan="6" class="text-center text-muted">No trips assigned yet.</td></tr>'}</tbody>
            </table>
        </div>
        <div class="card border-0 shadow-sm p-3">
            <h5 class="fw-bold mb-2">Trip Alerts</h5>
            ${notifs.map(n=>`<div class="alert alert-light border py-2 mb-2 small"><strong>[${n.type}]</strong> ${escapeHtml(n.message)}</div>`).join('') || '<p class="text-muted small">No alerts.</p>'}
        </div>
    `;
}

async function toggleDriverAvail(avail) {
    await api('/api/driver/availability', 'POST', { available: avail });
    showToast('Availability updated!');
    renderDriverDashboard();
}

async function updateTrip(bookingId, tripStatus) {
    await api(`/api/driver/trips/${bookingId}/status`, 'POST', { tripStatus });
    showToast(`Trip status updated to ${tripStatus}`);
    renderDriverDashboard();
}

// =========================================================================
// 4. FLEET MANAGER DASHBOARD (Branch-Scoped Fleet + Maintenance + Create Staff/Driver)
// =========================================================================
async function renderFleetManagerDashboard() {
    const [vehicles, records, alerts, users, report] = await Promise.all([
        api('/api/fleet/vehicles'),
        api('/api/maintenance'),
        api('/api/maintenance/alerts'),
        api('/api/admin/users'),
        api('/api/reports/analytics')
    ]);
    fleetVehiclesCache = vehicles;
    const topPending = (report.mostRentedPendingMaintenance || [])[0];

    const myBranch = currentUser && currentUser.branch ? currentUser.branch : null;
    const branchLabel = myBranch ? `${escapeHtml(myBranch.name)} (${escapeHtml(myBranch.city)})` : 'No Branch Assigned';
    const branchOptions = myBranch
        ? `<option value="${myBranch.id}" selected>${escapeHtml(myBranch.name)} (${escapeHtml(myBranch.city)})</option>`
        : '<option value="">No Branch Assigned</option>';

    document.getElementById('dashboardContent').innerHTML = `
        <div class="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
            <div>
                <h3 class="fw-bold mb-0">Fleet Manager Dashboard</h3>
                <small class="text-muted"><i class="bi bi-building me-1"></i>Assigned Branch: <strong>${branchLabel}</strong></small>
            </div>
            <ul class="nav nav-pills">
                <li class="nav-item"><button class="nav-link active" data-bs-toggle="pill" data-bs-target="#fmFleet">Fleet Management</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#fmReports">Branch Reports</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#fmMaint">Maintenance (${alerts.length} Due)</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#fmUsers">Create Staff / Driver</button></li>
            </ul>
        </div>

        ${topPending ? `<div class="alert alert-warning d-flex align-items-center gap-2 py-2">
            <i class="bi bi-wrench-adjustable-circle-fill fs-4"></i>
            <div><strong>Most rented vehicle pending maintenance:</strong> ${escapeHtml(topPending.vehicle)} — rented ${topPending.timesRented} times.
            <span class="text-muted">${escapeHtml(topPending.reason)}</span></div></div>` : ''}

        <div class="tab-content">
            <!-- Branch Reports (scoped to the manager's own branch by the server) -->
            <div class="tab-pane fade" id="fmReports">${renderReportHtml(report)}</div>

            <!-- Fleet -->
            <div class="tab-pane fade show active" id="fmFleet">
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Add / Update Vehicle</h6>
                            <form onsubmit="saveVehicle(event)">
                                <input type="hidden" id="vId">
                                <input id="vPlate" class="form-control form-control-sm mb-2" placeholder="Number Plate (e.g. PES-909)" required>
                                <input id="vModel" class="form-control form-control-sm mb-2" placeholder="Make & Model" required>
                                <select id="vCat" class="form-select form-select-sm mb-2">${categoriesCache.map(c=>`<option value="${c.id}">${c.name} ($${c.baseDailyRate}/day)</option>`).join('')}</select>
                                <select id="vBranch" class="form-select form-select-sm mb-2" disabled>${branchOptions}</select>
                                <div class="row g-2 mb-2">
                                    <div class="col-6"><input type="number" id="vRate" class="form-control form-control-sm" placeholder="Daily Rate $" required></div>
                                    <div class="col-6"><select id="vTrans" class="form-select form-select-sm"><option>Automatic</option><option>Manual</option></select></div>
                                </div>
                                <div class="row g-2 mb-2">
                                    <div class="col-6"><input type="number" id="vMileage" class="form-control form-control-sm" placeholder="Mileage km" value="10000"></div>
                                    <div class="col-6"><input type="number" id="vNextKm" class="form-control form-control-sm" placeholder="Next Service km" value="15000"></div>
                                </div>
                                <input id="vPhoto" class="form-control form-control-sm mb-2" placeholder="Photo URL (optional)">
                                <button class="btn btn-primary btn-sm w-100">Save Vehicle</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Branch Fleet Inventory (${vehicles.length})</h6>
                            <div class="table-responsive"><table class="table table-sm align-middle">
                                <thead class="table-light"><tr><th>Plate</th><th>Model & Category</th><th>Branch</th><th>Rate</th><th>Mileage</th><th>Status</th><th>Action</th></tr></thead>
                                <tbody>${vehicles.map(v=>`<tr>
                                    <td class="fw-bold">${v.numberPlate}</td>
                                    <td>${escapeHtml(v.makeModel)}<br><small class="text-muted">${v.category.name} • ${v.transmission}</small></td>
                                    <td>${v.branch.name}</td>
                                    <td>$${v.dailyRate}</td>
                                    <td>${v.mileage} km ${v.serviceDue ? '<span class="badge bg-danger">Service Due</span>' : ''}</td>
                                    <td>${statusBadge(v.status)}</td>
                                    <td class="text-nowrap">
                                        <button class="btn btn-outline-primary btn-sm" title="Edit daily rate" onclick="openEditRateModal(${v.id})"><i class="bi bi-pencil-square"></i></button>
                                        <button class="btn btn-outline-danger btn-sm" title="Remove vehicle" onclick="deleteVehicle(${v.id})"><i class="bi bi-trash"></i></button>
                                    </td>
                                </tr>`).join('') || '<tr><td colspan="7" class="text-muted">No vehicles in your branch yet.</td></tr>'}</tbody>
                            </table></div>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Maintenance -->
            <div class="tab-pane fade" id="fmMaint">
                ${alerts.length ? `<div class="alert alert-danger"><strong>Service Due Alerts:</strong> ${alerts.map(a=>`${a.makeModel} (${a.numberPlate} - ${a.mileage} km)`).join(', ')}</div>` : ''}
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Schedule Maintenance</h6>
                            <form onsubmit="scheduleMaint(event)">
                                <select id="mVeh" class="form-select form-select-sm mb-2">${vehicles.filter(v=>v.status!=='Rented').map(v=>`<option value="${v.id}">${v.numberPlate} - ${v.makeModel} (${v.status})</option>`).join('')}</select>
                                <input id="mDesc" class="form-control form-control-sm mb-2" placeholder="Service description (e.g. Oil & Brake Check)" required>
                                <input type="date" id="mDate" class="form-control form-control-sm mb-2" value="${todayStr(0)}">
                                <input type="number" id="mCost" class="form-control form-control-sm mb-2" placeholder="Estimated Cost $" value="80">
                                <button class="btn btn-warning btn-sm w-100 fw-semibold">Put Under Maintenance</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Branch Maintenance History</h6>
                            <table class="table table-sm align-middle">
                                <thead><tr><th>Vehicle</th><th>Task</th><th>Date</th><th>Cost</th><th>Status</th><th>Action</th></tr></thead>
                                <tbody>${records.map(r=>`<tr>
                                    <td>${r.vehicle.numberPlate} (${escapeHtml(r.vehicle.makeModel)})</td>
                                    <td>${escapeHtml(r.description)}</td>
                                    <td>${r.scheduledDate}</td>
                                    <td>$${r.cost}</td>
                                    <td>${statusBadge(r.status)}</td>
                                    <td>${r.status==='SCHEDULED' ? `<button class="btn btn-success btn-sm" onclick="completeMaint(${r.id})">Complete</button>` : (r.completedDate || 'Done')}</td>
                                </tr>`).join('') || '<tr><td colspan="6" class="text-muted">No maintenance records yet.</td></tr>'}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Manager User Creation (Branch Staff / Driver for own branch only) -->
            <div class="tab-pane fade" id="fmUsers">
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-2">Create Operational Account</h6>
                            <p class="small text-muted">Fleet Manager can create Branch Staff and Driver accounts for <strong>${branchLabel}</strong> only. Customers must register via the Sign Up page.</p>
                            <form onsubmit="createAccount(event, 'FLEET_MANAGER')">
                                <input id="uName" class="form-control form-control-sm mb-2" placeholder="Full Name" required>
                                <input type="email" id="uEmail" class="form-control form-control-sm mb-2" placeholder="Email" required>
                                <input type="password" id="uPass" class="form-control form-control-sm mb-2" placeholder="Password" required>
                                <input id="uPhone" class="form-control form-control-sm mb-2" placeholder="Phone">
                                <select id="uRole" class="form-select form-select-sm mb-2">
                                    <option value="BRANCH_STAFF">Branch Staff</option>
                                    <option value="DRIVER">Driver</option>
                                </select>
                                <select id="uBranch" class="form-select form-select-sm mb-2" disabled>${branchOptions}</select>
                                <button class="btn btn-primary btn-sm w-100">Create Account</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Branch Team & Customer Accounts</h6>
                            <table class="table table-sm"><thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Branch</th><th>Status</th></tr></thead>
                                <tbody>${users.map(u=>`<tr><td>${escapeHtml(u.fullName)}</td><td>${escapeHtml(u.email)}</td><td><span class="badge bg-info text-dark">${u.role}</span></td><td>${u.branch ? u.branch.name : '-'}</td><td>${u.active ? '<span class="badge bg-success">Active</span>' : '<span class="badge bg-danger">Inactive</span>'}</td></tr>`).join('') || '<tr><td colspan="5" class="text-muted">No accounts in your branch yet.</td></tr>'}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

async function saveVehicle(e) {
    e.preventDefault();
    try {
        await api('/api/fleet/vehicles', 'POST', {
            id: document.getElementById('vId').value || null,
            numberPlate: document.getElementById('vPlate').value,
            makeModel: document.getElementById('vModel').value,
            categoryId: document.getElementById('vCat').value,
            branchId: document.getElementById('vBranch').value,
            dailyRate: document.getElementById('vRate').value,
            transmission: document.getElementById('vTrans').value,
            mileage: document.getElementById('vMileage').value,
            nextServiceMileage: document.getElementById('vNextKm').value,
            photoUrl: document.getElementById('vPhoto').value
        });
        showToast('Vehicle saved!');
        renderFleetManagerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

function openEditRateModal(vehicleId) {
    const v = fleetVehiclesCache.find(x => x.id === vehicleId);
    if (!v) return;
    document.getElementById('appModalTitle').textContent = `Edit Daily Rate: ${v.makeModel} (${v.numberPlate})`;
    document.getElementById('appModalBody').innerHTML = `
        <form onsubmit="submitVehicleRate(event, ${v.id})">
            <p class="small text-muted mb-3">Current rate: <strong>${money(v.dailyRate)}/day</strong> (category default ${money(v.category.baseDailyRate)}/day).
                The new rate applies to <strong>new bookings only</strong>. Existing bookings keep the rate they were made at.</p>
            <label class="form-label small fw-semibold">New Daily Rate ($)</label>
            <input type="number" id="newRate" class="form-control mb-3" min="0.01" step="0.01" value="${v.dailyRate}" required>
            <button class="btn btn-primary w-100">Save New Rate</button>
        </form>`;
    document.getElementById('appModalFooter').innerHTML = '<button class="btn btn-secondary" data-bs-dismiss="modal">Close</button>';
    modalInstance.show();
}

async function submitVehicleRate(e, vehicleId) {
    e.preventDefault();
    try {
        await api(`/api/fleet/vehicles/${vehicleId}/rate`, 'PUT', { dailyRate: document.getElementById('newRate').value });
        modalInstance.hide();
        showToast('Daily rate updated!');
        renderFleetManagerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function deleteVehicle(id) {
    try {
        await api(`/api/fleet/vehicles/${id}`, 'DELETE');
        showToast('Vehicle removed.');
        renderFleetManagerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function scheduleMaint(e) {
    e.preventDefault();
    try {
        await api('/api/maintenance', 'POST', {
            vehicleId: document.getElementById('mVeh').value,
            description: document.getElementById('mDesc').value,
            scheduledDate: document.getElementById('mDate').value,
            cost: document.getElementById('mCost').value
        });
        showToast('Vehicle placed Under Maintenance!');
        renderFleetManagerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function completeMaint(id) {
    await api(`/api/maintenance/${id}/complete`, 'POST');
    showToast('Maintenance completed! Vehicle is Available again.');
    renderFleetManagerDashboard();
}

// =========================================================================
// 5. ADMIN DASHBOARD (All Users + Branches + Categories/Rates + Executive Reports)
// =========================================================================
async function renderAdminDashboard() {
    const [users, report] = await Promise.all([api('/api/admin/users'), api('/api/reports/analytics')]);
    branchesCache = await api('/api/admin/branches');
    categoriesCache = await api('/api/admin/categories');

    document.getElementById('dashboardContent').innerHTML = `
        <div class="d-flex justify-content-between align-items-center mb-3 flex-wrap gap-2">
            <h3 class="fw-bold mb-0">Admin Control Panel</h3>
            <ul class="nav nav-pills">
                <li class="nav-item"><button class="nav-link active" data-bs-toggle="pill" data-bs-target="#adReports">Executive Reports</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#adUsers">User Accounts (Staff / Drivers / Managers)</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#adBranches">Branches</button></li>
                <li class="nav-item"><button class="nav-link" data-bs-toggle="pill" data-bs-target="#adCats">Categories & Rates</button></li>
            </ul>
        </div>
        <div class="tab-content">
            <div class="tab-pane fade show active" id="adReports">${renderReportHtml(report)}</div>

            <!-- All Users -->
            <div class="tab-pane fade" id="adUsers">
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-2">Create Staff / Driver / Manager / Admin</h6><p class="small text-muted">Customers can only register via the Sign Up page.</p>
                            <form onsubmit="createAccount(event, 'ADMIN')">
                                <input id="uName" class="form-control form-control-sm mb-2" placeholder="Full Name" required>
                                <input type="email" id="uEmail" class="form-control form-control-sm mb-2" placeholder="Email" required>
                                <input type="password" id="uPass" class="form-control form-control-sm mb-2" placeholder="Password" required>
                                <input id="uPhone" class="form-control form-control-sm mb-2" placeholder="Phone">
                                <select id="uRole" class="form-select form-select-sm mb-2">
                                    <option value="ADMIN">Admin</option>
                                    <option value="FLEET_MANAGER">Fleet Manager</option>
                                    <option value="BRANCH_STAFF">Branch Staff</option>
                                    <option value="DRIVER">Driver</option>
                                </select>
                                <select id="uBranch" class="form-select form-select-sm mb-2">${branchesCache.map(b=>`<option value="${b.id}">${b.name}</option>`).join('')}</select>
                                <button class="btn btn-primary btn-sm w-100">Create Account</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">All System Accounts (${users.length})</h6>
                            <table class="table table-sm align-middle">
                                <thead><tr><th>Name</th><th>Email</th><th>Role</th><th>Branch</th><th>Status</th><th>Action</th></tr></thead>
                                <tbody>${users.map(u=>`<tr>
                                    <td>${escapeHtml(u.fullName)}</td><td>${escapeHtml(u.email)}</td>
                                    <td><span class="badge bg-primary">${u.role}</span></td>
                                    <td>${u.branch ? u.branch.name : '-'}</td>
                                    <td>${u.active ? '<span class="badge bg-success">Active</span>' : '<span class="badge bg-danger">Disabled</span>'}</td>
                                    <td><button class="btn btn-outline-secondary btn-sm" onclick="toggleUser(${u.id})">Toggle</button></td>
                                </tr>`).join('')}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Branches -->
            <div class="tab-pane fade" id="adBranches">
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Add Branch</h6>
                            <form onsubmit="saveBranch(event)">
                                <input id="brName" class="form-control form-control-sm mb-2" placeholder="Branch Name" required>
                                <input id="brCity" class="form-control form-control-sm mb-2" placeholder="City" required>
                                <input id="brAddr" class="form-control form-control-sm mb-2" placeholder="Address">
                                <input id="brPhone" class="form-control form-control-sm mb-2" placeholder="Phone">
                                <button class="btn btn-primary btn-sm w-100">Save Branch</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Branches</h6>
                            <table class="table table-sm"><thead><tr><th>Name</th><th>City</th><th>Address</th><th>Phone</th></tr></thead>
                                <tbody>${branchesCache.map(b=>`<tr><td class="fw-bold">${escapeHtml(b.name)}</td><td>${escapeHtml(b.city)}</td><td>${escapeHtml(b.address)}</td><td>${escapeHtml(b.phone)}</td></tr>`).join('')}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>

            <!-- Categories & Rates -->
            <div class="tab-pane fade" id="adCats">
                <div class="row g-3">
                    <div class="col-md-4">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3" id="catFormTitle">Add Category & Rates</h6>
                            <form onsubmit="saveCategory(event)">
                                <input type="hidden" id="catId">
                                <input id="catName" class="form-control form-control-sm mb-2" placeholder="Category Name (e.g. Executive)" required>
                                <input type="number" step="0.01" id="catBase" class="form-control form-control-sm mb-2" placeholder="Base Daily Rate $" required>
                                <input type="number" step="0.01" id="catDrv" class="form-control form-control-sm mb-2" placeholder="Driver Daily Fee $" required>
                                <input type="number" step="0.01" id="catLate" class="form-control form-control-sm mb-2" placeholder="Late Fine / Hour $" required>
                                <input type="number" step="0.01" id="catKm" class="form-control form-control-sm mb-2" placeholder="Extra Km Rate $" required>
                                <input type="number" step="0.01" id="catDep" class="form-control form-control-sm mb-2" placeholder="Security Deposit $" required>
                                <div class="form-check mb-2"><input type="checkbox" id="catSelf" class="form-check-input" checked><label class="form-check-label small">Allow Self-Drive (LSP)</label></div>
                                <button class="btn btn-primary btn-sm w-100">Save Category</button>
                                <button type="button" class="btn btn-outline-secondary btn-sm w-100 mt-2 d-none" id="catCancelBtn" onclick="resetCategoryForm()">Cancel Editing</button>
                            </form>
                        </div>
                    </div>
                    <div class="col-md-8">
                        <div class="card border-0 shadow-sm p-3">
                            <h6 class="fw-bold mb-3">Vehicle Categories & Tariff Rates</h6>
                            <table class="table table-sm"><thead><tr><th>Category</th><th>Daily</th><th>Driver/Day</th><th>Late/Hr</th><th>Extra Km</th><th>Deposit</th><th>Self-Drive</th><th></th></tr></thead>
                                <tbody>${categoriesCache.map(c=>`<tr>
                                    <td class="fw-bold">${c.name}</td><td>$${c.baseDailyRate}</td><td>$${c.driverDailyFee}</td>
                                    <td>$${c.lateFeePerHour}</td><td>$${c.extraKmRate}</td><td>$${c.securityDeposit}</td>
                                    <td>${c.selfDriveAllowed ? '<span class="badge bg-success">Yes</span>' : '<span class="badge bg-danger">Driver Only</span>'}</td>
                                    <td><button class="btn btn-outline-primary btn-sm" onclick="editCategory(${c.id})"><i class="bi bi-pencil-square me-1"></i>Edit</button></td>
                                </tr>`).join('')}</tbody>
                            </table>
                        </div>
                    </div>
                </div>
            </div>
        </div>
    `;
}

function renderReportHtml(r) {
    const revEntries = Object.entries(r.revenuePerBranch || {});
    const rentedCars = r.rentedCarsReport || [];
    const pendingMaint = r.mostRentedPendingMaintenance || [];
    return `
        <div class="d-flex justify-content-between align-items-center mb-3">
            <div>
                <h5 class="fw-bold mb-0">Fleet, Rented Cars & Revenue Analytics</h5>
                <small class="text-muted"><i class="bi bi-building me-1"></i>Scope: <strong>${escapeHtml(r.scope || 'All branches')}</strong></small>
            </div>
            <a href="/api/reports/export-csv" class="btn btn-success btn-sm"><i class="bi bi-download me-1"></i>Export CSV Report</a>
        </div>
        <div class="row g-3 mb-4">
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Total Rented Cars</small><h4 class="fw-bold text-primary mb-0">${r.totalRentedCars || 0}</h4></div></div>
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Total Revenue</small><h4 class="fw-bold text-success mb-0">$${Number(r.totalRevenue || 0).toFixed(2)}</h4></div></div>
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Damage Charges</small><h4 class="fw-bold text-danger mb-0">$${Number(r.totalDamageCharges || 0).toFixed(2)}</h4></div></div>
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Active Rentals</small><h4 class="fw-bold text-info mb-0">${r.activeRentals || 0}</h4></div></div>
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Total Fleet</small><h4 class="fw-bold mb-0">${r.totalVehicles || 0}</h4></div></div>
            <div class="col-md-2"><div class="card kpi-card p-3"><small class="text-muted">Fleet Usage</small><h4 class="fw-bold text-warning mb-0">${r.fleetUsagePercent || 0}%</h4></div></div>
        </div>
        <div class="card border-0 shadow-sm p-3 mb-4 border-start border-warning border-4">
            <h6 class="fw-bold mb-1"><i class="bi bi-wrench-adjustable-circle-fill text-warning me-1"></i>Most Rented Vehicles Pending Maintenance</h6>
            <p class="small text-muted mb-2">Heavily used vehicles that have a scheduled service or are past their service mileage/date, most rented first.</p>
            <div class="table-responsive"><table class="table table-sm align-middle mb-0">
                <thead class="table-light"><tr><th>#</th><th>Vehicle</th><th>Branch</th><th>Times Rented</th><th>Status</th><th>Maintenance Pending</th></tr></thead>
                <tbody>${pendingMaint.map((m, i) => `<tr>
                    <td>${i + 1}</td>
                    <td class="fw-bold">${escapeHtml(m.vehicle)}</td>
                    <td>${escapeHtml(m.branch)}</td>
                    <td><span class="badge bg-primary">${m.timesRented}</span></td>
                    <td>${statusBadge(m.status)}</td>
                    <td class="small">${escapeHtml(m.reason)}</td>
                </tr>`).join('') || '<tr><td colspan="6" class="text-success text-center">No rented vehicle is waiting for maintenance.</td></tr>'}</tbody>
            </table></div>
        </div>
        <div class="row g-3">
            <div class="col-md-7"><div class="card border-0 shadow-sm p-3">
                <h6 class="fw-bold mb-3">Rented Cars Report & Revenue Totals</h6>
                <table class="table table-sm align-middle">
                    <thead class="table-light"><tr><th>Vehicle</th><th>Times Rented</th><th>Damage Charges ($)</th><th>Total Amount ($)</th></tr></thead>
                    <tbody>${rentedCars.map(m=>`<tr>
                        <td>${escapeHtml(m.vehicle)}</td>
                        <td class="fw-bold">${m.timesRented}</td>
                        <td class="text-danger">$${Number(m.damageCharges || 0).toFixed(2)}</td>
                        <td class="fw-bold text-success">$${Number(m.totalAmount || 0).toFixed(2)}</td>
                    </tr>`).join('') || '<tr><td colspan="4" class="text-muted">No rented cars yet.</td></tr>'}</tbody>
                    <tfoot class="table-light fw-bold">
                        <tr>
                            <td>GRAND TOTAL</td>
                            <td>${r.totalRentedCars || 0}</td>
                            <td class="text-danger">$${Number(r.totalDamageCharges || 0).toFixed(2)}</td>
                            <td class="text-success">$${Number(r.totalRevenue || 0).toFixed(2)}</td>
                        </tr>
                    </tfoot>
                </table>
            </div></div>
            <div class="col-md-5"><div class="card border-0 shadow-sm p-3">
                <h6 class="fw-bold mb-3">Revenue per Branch</h6>
                <table class="table table-sm"><thead><tr><th>Branch</th><th>Revenue ($)</th></tr></thead>
                    <tbody>${revEntries.map(([k,v])=>`<tr><td>${escapeHtml(k)}</td><td class="fw-bold text-success">$${Number(v).toFixed(2)}</td></tr>`).join('')}</tbody>
                </table>
            </div></div>
        </div>`;
}

async function createAccount(e, callerRole) {
    e.preventDefault();
    try {
        await api('/api/admin/users', 'POST', {
            fullName: document.getElementById('uName').value,
            email: document.getElementById('uEmail').value,
            password: document.getElementById('uPass').value,
            phone: document.getElementById('uPhone').value,
            role: document.getElementById('uRole').value,
            branchId: document.getElementById('uBranch').value
        });
        showToast('User account created!');
        if (callerRole === 'ADMIN') renderAdminDashboard(); else renderFleetManagerDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

async function toggleUser(id) {
    await api(`/api/admin/users/${id}/toggle-active`, 'PUT');
    showToast('User account status updated.');
    renderAdminDashboard();
}

async function saveBranch(e) {
    e.preventDefault();
    try {
        await api('/api/admin/branches', 'POST', {
            name: document.getElementById('brName').value,
            city: document.getElementById('brCity').value,
            address: document.getElementById('brAddr').value,
            phone: document.getElementById('brPhone').value
        });
        showToast('Branch added!');
        renderAdminDashboard();
    } catch (err) { showToast(err.message, 'danger'); }
}

function editCategory(id) {
    const c = categoriesCache.find(x => x.id === id);
    if (!c) return;
    document.getElementById('catId').value = c.id;
    document.getElementById('catName').value = c.name;
    document.getElementById('catBase').value = c.baseDailyRate;
    document.getElementById('catDrv').value = c.driverDailyFee;
    document.getElementById('catLate').value = c.lateFeePerHour;
    document.getElementById('catKm').value = c.extraKmRate;
    document.getElementById('catDep').value = c.securityDeposit;
    document.getElementById('catSelf').checked = c.selfDriveAllowed;
    document.getElementById('catFormTitle').textContent = `Edit Category: ${c.name}`;
    document.getElementById('catCancelBtn').classList.remove('d-none');
    document.getElementById('catName').focus();
}

function resetCategoryForm() {
    renderAdminDashboard().then(() => {
        const tab = document.querySelector('[data-bs-target="#adCats"]');
        if (tab) bootstrap.Tab.getOrCreateInstance(tab).show();
    });
}

async function saveCategory(e) {
    e.preventDefault();
    try {
        await api('/api/admin/categories', 'POST', {
            id: document.getElementById('catId').value || null,
            name: document.getElementById('catName').value,
            baseDailyRate: parseFloat(document.getElementById('catBase').value),
            driverDailyFee: parseFloat(document.getElementById('catDrv').value),
            lateFeePerHour: parseFloat(document.getElementById('catLate').value),
            extraKmRate: parseFloat(document.getElementById('catKm').value),
            securityDeposit: parseFloat(document.getElementById('catDep').value),
            selfDriveAllowed: document.getElementById('catSelf').checked
        });
        showToast('Vehicle category & rates saved!');
        await renderAdminDashboard();
        const tab = document.querySelector('[data-bs-target="#adCats"]');
        if (tab) bootstrap.Tab.getOrCreateInstance(tab).show();
    } catch (err) { showToast(err.message, 'danger'); }
}
