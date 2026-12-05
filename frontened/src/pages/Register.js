import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage, registerCollege, registerMentor, registerUser } from '../services/api';
import AuthLayout, { Alert, RoleTabs, inputClass } from '../components/AuthLayout';

const passwordProblem = (p) => {
    if (p.length < 8) return 'Password must be at least 8 characters.';
    if (!/[A-Za-z]/.test(p) || !/[0-9]/.test(p)) return 'Password must contain at least one letter and one number.';
    return null;
};

function Register() {
    const navigate = useNavigate();
    const location = useLocation();
    const initialRole = new URLSearchParams(location.search).get('role');
    const [form, setForm] = useState({
        name: '', email: '', password: '', confirm: '',
        role: ['USER', 'MENTOR', 'COLLEGE'].includes(initialRole) ? initialRole : 'USER',
        skills: '', experience: '', designation: '', pricePerHour: '',
        phone: '', city: '', address: '', contactPerson: '', agree: false
    });
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const set = (name, value) => setForm(f => ({ ...f, [name]: value }));
    const handleChange = (e) => set(e.target.name, e.target.type === 'checkbox' ? e.target.checked : e.target.value);

    const validate = () => {
        if (!form.name.trim()) return 'Please enter a name.';
        if (!/^\S+@\S+\.\S+$/.test(form.email.trim())) return 'Please enter a valid email.';
        const pw = passwordProblem(form.password);
        if (pw) return pw;
        if (form.password !== form.confirm) return 'Passwords do not match.';
        if (form.role === 'MENTOR') {
            if (!form.skills.trim()) return 'Please list your skills.';
            const price = Number(form.pricePerHour);
            if (!price || price < 1 || price > 100000) return 'Price per hour must be between ₹1 and ₹1,00,000.';
        }
        if (!form.agree) return 'Please accept the Terms and Privacy Policy.';
        return null;
    };

    const handleRegister = async (e) => {
        e.preventDefault();
        const problem = validate();
        if (problem) { setError(problem); return; }
        setError('');
        setLoading(true);
        const base = { name: form.name.trim(), email: form.email.trim(), password: form.password };
        try {
            let res;
            if (form.role === 'MENTOR') {
                res = await registerMentor({
                    ...base, skills: form.skills, experience: form.experience,
                    designation: form.designation, pricePerHour: Number(form.pricePerHour)
                });
            } else if (form.role === 'COLLEGE') {
                res = await registerCollege({
                    ...base, phone: form.phone, city: form.city, address: form.address, contactPerson: form.contactPerson
                });
            } else {
                res = await registerUser(base);
            }
            const parts = ['Account created!'];
            if (res.data?.emailVerified === false) parts.push('Please check your inbox and verify your email before logging in.');
            if (form.role === 'MENTOR') parts.push('Your mentor profile will be visible to students after our team reviews it.');
            if (form.role === 'COLLEGE') parts.push('Contact us to activate a plan before booking sessions.');
            navigate('/login', { state: { message: parts.join(' ') } });
        } catch (err) {
            setError(errorMessage(err, 'Registration failed. Please try again.'));
            setLoading(false);
        }
    };

    return (
        <AuthLayout title="Create your account 🚀">
            <Alert>{error}</Alert>
            <form onSubmit={handleRegister} noValidate>
                <RoleTabs label="Register as" value={form.role} onChange={(r) => set('role', r)} />

                <div className="space-y-3 mb-4">
                    <input name="name" value={form.name} onChange={handleChange} maxLength={form.role === 'COLLEGE' ? 200 : 100}
                        aria-label={form.role === 'COLLEGE' ? 'College name' : 'Full name'}
                        placeholder={form.role === 'COLLEGE' ? 'College Name (e.g. IIT Delhi)' : 'Full Name'} className={inputClass} />
                    <input name="email" type="email" autoComplete="email" value={form.email} onChange={handleChange}
                        aria-label="Email" placeholder="Email Address" className={inputClass} />
                    <input name="password" type="password" autoComplete="new-password" value={form.password} onChange={handleChange}
                        aria-label="Password" placeholder="Password (8+ characters, letters and numbers)" className={inputClass} />
                    <input name="confirm" type="password" autoComplete="new-password" value={form.confirm} onChange={handleChange}
                        aria-label="Confirm password" placeholder="Confirm Password" className={inputClass} />
                </div>

                {form.role === 'MENTOR' && (
                    <div className="space-y-3 mb-4">
                        <input name="skills" value={form.skills} onChange={handleChange} maxLength={2000}
                            aria-label="Skills" placeholder="Skills (Java, React, DSA)" className={inputClass} />
                        <input name="designation" value={form.designation} onChange={handleChange} maxLength={100}
                            aria-label="Designation" placeholder="Designation (e.g. SDE-2 at Flipkart)" className={inputClass} />
                        <input name="experience" value={form.experience} onChange={handleChange} maxLength={100}
                            aria-label="Experience" placeholder="Experience (e.g. 3 years)" className={inputClass} />
                        <input name="pricePerHour" type="number" min="1" max="100000" value={form.pricePerHour} onChange={handleChange}
                            aria-label="Price per hour" placeholder="Price per hour (₹, excluding GST)" className={inputClass} />
                    </div>
                )}

                {form.role === 'COLLEGE' && (
                    <div className="space-y-3 mb-4">
                        <input name="contactPerson" value={form.contactPerson} onChange={handleChange} maxLength={100}
                            aria-label="Contact person" placeholder="Contact Person Name (TPO)" className={inputClass} />
                        <input name="phone" type="tel" value={form.phone} onChange={handleChange} maxLength={20}
                            aria-label="Phone" placeholder="Phone Number" className={inputClass} />
                        <input name="city" value={form.city} onChange={handleChange} maxLength={100}
                            aria-label="City" placeholder="City (e.g. Delhi)" className={inputClass} />
                        <input name="address" value={form.address} onChange={handleChange} maxLength={500}
                            aria-label="Address" placeholder="College Address" className={inputClass} />
                    </div>
                )}

                <label className="flex gap-2 items-start text-sm text-slate-400 mb-4">
                    <input type="checkbox" name="agree" checked={form.agree} onChange={handleChange} className="mt-1" />
                    <span>
                        I agree to the <Link to="/terms-and-conditions" className="text-indigo-400 hover:underline">Terms</Link>,{' '}
                        <Link to="/privacy-policy" className="text-indigo-400 hover:underline">Privacy Policy</Link> and{' '}
                        <Link to="/refund-policy" className="text-indigo-400 hover:underline">Refund Policy</Link>.
                    </span>
                </label>

                <button type="submit" disabled={loading}
                    className="w-full py-4 bg-indigo-600 rounded-xl font-semibold text-lg hover:bg-indigo-700 transition disabled:opacity-50">
                    {loading ? 'Creating account...' : 'Create account'}
                </button>
            </form>

            <p className="text-center text-slate-400 mt-4">
                Already have an account? <Link to="/login" className="text-indigo-400 hover:underline">Log in</Link>
            </p>
        </AuthLayout>
    );
}

export default Register;
