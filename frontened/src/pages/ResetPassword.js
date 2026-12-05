import React, { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage, resetPassword } from '../services/api';
import AuthLayout, { Alert, inputClass } from '../components/AuthLayout';

function ResetPassword() {
    const navigate = useNavigate();
    const token = new URLSearchParams(useLocation().search).get('token');
    const [password, setPassword] = useState('');
    const [confirm, setConfirm] = useState('');
    const [error, setError] = useState(token ? '' : 'This reset link is invalid.');
    const [loading, setLoading] = useState(false);

    const submit = async (e) => {
        e.preventDefault();
        if (password.length < 8 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) {
            setError('Password must be at least 8 characters and contain letters and numbers.');
            return;
        }
        if (password !== confirm) { setError('Passwords do not match.'); return; }
        setLoading(true);
        try {
            await resetPassword(token, password);
            navigate('/login', { state: { message: 'Password updated. You can now log in.' } });
        } catch (err) {
            setError(errorMessage(err));
            setLoading(false);
        }
    };

    return (
        <AuthLayout title="Choose a new password">
            <Alert>{error}</Alert>
            {token && (
                <form onSubmit={submit} noValidate className="space-y-3">
                    <input type="password" autoComplete="new-password" aria-label="New password" placeholder="New password"
                        value={password} onChange={(e) => setPassword(e.target.value)} className={inputClass} />
                    <input type="password" autoComplete="new-password" aria-label="Confirm new password" placeholder="Confirm new password"
                        value={confirm} onChange={(e) => setConfirm(e.target.value)} className={inputClass} />
                    <button type="submit" disabled={loading}
                        className="w-full py-4 bg-indigo-600 rounded-xl font-semibold hover:bg-indigo-700 transition disabled:opacity-50">
                        {loading ? 'Saving...' : 'Update password'}
                    </button>
                </form>
            )}
            <p className="text-center text-slate-400 mt-4"><Link to="/forgot-password" className="text-indigo-400 hover:underline">Request a new link</Link></p>
        </AuthLayout>
    );
}

export default ResetPassword;
