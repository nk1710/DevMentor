import React, { useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { errorMessage, requestPasswordReset } from '../services/api';
import AuthLayout, { Alert, RoleTabs, inputClass } from '../components/AuthLayout';

function ForgotPassword() {
    const location = useLocation();
    const initial = new URLSearchParams(location.search).get('role');
    const [role, setRole] = useState(['USER', 'MENTOR', 'COLLEGE'].includes(initial) ? initial : 'USER');
    const [email, setEmail] = useState('');
    const [sent, setSent] = useState(false);
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);

    const submit = async (e) => {
        e.preventDefault();
        if (!email.trim()) { setError('Please enter your email.'); return; }
        setLoading(true);
        setError('');
        try {
            await requestPasswordReset(email.trim(), role);
            setSent(true);
        } catch (err) {
            setError(errorMessage(err));
        }
        setLoading(false);
    };

    return (
        <AuthLayout title="Forgot password?" subtitle="We'll email you a link to reset it">
            {sent ? (
                <Alert type="success">
                    If an account exists for {email}, a reset link is on its way. The link is valid for 1 hour.
                </Alert>
            ) : (
                <form onSubmit={submit} noValidate>
                    <Alert>{error}</Alert>
                    <RoleTabs label="Account type" value={role} onChange={setRole} />
                    <input type="email" autoComplete="email" aria-label="Email" placeholder="your@email.com" value={email}
                        onChange={(e) => setEmail(e.target.value)} className={`${inputClass} mb-6`} />
                    <button type="submit" disabled={loading}
                        className="w-full py-4 bg-indigo-600 rounded-xl font-semibold hover:bg-indigo-700 transition disabled:opacity-50">
                        {loading ? 'Sending...' : 'Send reset link'}
                    </button>
                </form>
            )}
            <p className="text-center text-slate-400 mt-4"><Link to="/login" className="text-indigo-400 hover:underline">Back to login</Link></p>
        </AuthLayout>
    );
}

export default ForgotPassword;
