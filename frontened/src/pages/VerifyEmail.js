import React, { useEffect, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { errorMessage, verifyEmail } from '../services/api';
import AuthLayout, { Alert } from '../components/AuthLayout';

function VerifyEmail() {
    const token = new URLSearchParams(useLocation().search).get('token');
    const [state, setState] = useState({ status: token ? 'loading' : 'error', message: token ? '' : 'This verification link is invalid.' });
    const started = useRef(false);

    useEffect(() => {
        if (!token || started.current) return;
        started.current = true; // tokens are single-use: never submit twice
        verifyEmail(token)
            .then(() => setState({ status: 'ok', message: 'Your email is verified. You can now log in.' }))
            .catch(err => setState({ status: 'error', message: errorMessage(err) }));
    }, [token]);

    return (
        <AuthLayout title="Email verification">
            {state.status === 'loading' && <p className="text-slate-400 text-center">Verifying...</p>}
            {state.status === 'ok' && <Alert type="success">{state.message}</Alert>}
            {state.status === 'error' && <Alert>{state.message}</Alert>}
            <p className="text-center mt-4"><Link to="/login" className="text-indigo-400 hover:underline">Go to login</Link></p>
        </AuthLayout>
    );
}

export default VerifyEmail;
