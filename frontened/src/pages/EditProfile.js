import React, { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { dashboardPath, getCurrentUser, saveAuth, getToken } from '../utils/auth';
import {
  errorMessage, fileUrl, getCollegeById, getMentorById, getUserById,
  updateCollegeProfile, updateMentorProfile, updateUserProfile, uploadFile
} from '../services/api';
import { toast } from '../components/Toast';

const input = 'w-full bg-slate-900 border border-slate-700 rounded-xl px-4 py-3 text-white placeholder-slate-500 focus:outline-none focus:border-indigo-500';

const FIELDS = {
  USER: ['name', 'bio', 'skills', 'location', 'phone', 'linkedinUrl', 'githubUrl', 'resumeUrl'],
  MENTOR: ['name', 'bio', 'skills', 'location', 'phone', 'linkedinUrl', 'githubUrl', 'resumeUrl',
    'designation', 'experience', 'pricePerHour', 'isAvailable'],
  COLLEGE: ['name', 'phone', 'address', 'city', 'contactPerson']
};

const isHttpUrl = (v) => {
  if (!v) return true;
  try { const u = new URL(v); return u.protocol === 'https:' || u.protocol === 'http:'; } catch { return false; }
};

function Field({ label, children, hint }) {
  return (
    <label className="block">
      <span className="text-slate-400 text-sm mb-2 block">{label}</span>
      {children}
      {hint && <span className="text-slate-500 text-xs mt-1 block">{hint}</span>}
    </label>
  );
}

function EditProfile() {
  const navigate = useNavigate();
  const user = useMemo(() => getCurrentUser(), []);
  const role = user.role;
  const [form, setForm] = useState(null);
  const [resumeFile, setResumeFile] = useState(null);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    const load = role === 'MENTOR' ? getMentorById : role === 'COLLEGE' ? getCollegeById : getUserById;
    load(user.id).then(res => {
      const d = res.data;
      const f = {};
      FIELDS[role].forEach(k => { f[k] = d[k] ?? (k === 'isAvailable' ? true : ''); });
      setForm(f);
    }).catch(err => setError(errorMessage(err, 'Could not load your profile.')));
  }, [role, user.id]);

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    setForm({ ...form, [name]: type === 'checkbox' ? checked : value });
  };

  const handleSave = async (e) => {
    e.preventDefault();
    if (!form.name?.trim()) { toast.error('Name is required.'); return; }
    if (!isHttpUrl(form.linkedinUrl) || !isHttpUrl(form.githubUrl)) {
      toast.error('Links must start with https://');
      return;
    }
    if (role === 'MENTOR') {
      const p = Number(form.pricePerHour);
      if (!p || p < 1 || p > 100000) { toast.error('Price per hour must be between ₹1 and ₹1,00,000.'); return; }
      if (!form.skills?.trim()) { toast.error('Skills are required.'); return; }
    }
    setSaving(true);
    try {
      const payload = { ...form };
      if (role !== 'COLLEGE') {
        if (resumeFile) {
          if (resumeFile.size > 5 * 1024 * 1024) throw new Error('Resume must be under 5 MB.');
          const fd = new FormData();
          fd.append('file', resumeFile);
          fd.append('type', 'resume');
          payload.resumeUrl = (await uploadFile(fd)).data.url;
        } else {
          delete payload.resumeUrl; // unchanged
        }
      }
      if (role === 'MENTOR') payload.pricePerHour = Number(form.pricePerHour);
      const save = role === 'MENTOR' ? updateMentorProfile : role === 'COLLEGE' ? updateCollegeProfile : updateUserProfile;
      const res = await save(user.id, payload);
      if (res.data?.name && res.data.name !== user.name) {
        saveAuth({ ...user, name: res.data.name, token: getToken() });
      }
      if (payload.resumeUrl) setForm(f => ({ ...f, resumeUrl: payload.resumeUrl }));
      setResumeFile(null);
      toast.success('Profile saved!');
    } catch (err) {
      toast.error(err.response ? errorMessage(err, 'Save failed.') : (err.message || 'Save failed.'));
    }
    setSaving(false);
  };

  if (error) return <div className="min-h-screen bg-[#0f172a] text-red-400 flex items-center justify-center">{error}</div>;
  if (!form) return <div className="min-h-screen bg-[#0f172a] text-white flex items-center justify-center">Loading...</div>;

  return (
    <div className="min-h-screen bg-[#0f172a] text-white">
      <div className="max-w-2xl mx-auto px-6 py-12">
        <button onClick={() => navigate(dashboardPath(role))} className="text-slate-400 hover:text-white mb-6 text-sm">← Back to Dashboard</button>
        <h1 className="text-3xl font-bold mb-8">Edit Profile ✏️</h1>

        <form onSubmit={handleSave} className="bg-slate-800/50 rounded-2xl p-8 border border-slate-700 space-y-5">
          <Field label={role === 'COLLEGE' ? 'College name' : 'Full name'}>
            <input name="name" value={form.name} onChange={handleChange} maxLength={role === 'COLLEGE' ? 200 : 100} className={input} />
          </Field>

          {role === 'COLLEGE' ? (
            <>
              <Field label="Contact person (TPO)"><input name="contactPerson" value={form.contactPerson} onChange={handleChange} maxLength={100} className={input} /></Field>
              <Field label="Phone"><input name="phone" type="tel" value={form.phone} onChange={handleChange} maxLength={20} className={input} /></Field>
              <Field label="City"><input name="city" value={form.city} onChange={handleChange} maxLength={100} className={input} /></Field>
              <Field label="Address"><textarea name="address" rows={3} value={form.address} onChange={handleChange} maxLength={500} className={input} /></Field>
            </>
          ) : (
            <>
              <Field label="Bio"><textarea name="bio" rows={4} value={form.bio} onChange={handleChange} maxLength={2000}
                placeholder="Tell others about yourself..." className={input} /></Field>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <Field label="Location"><input name="location" value={form.location} onChange={handleChange} maxLength={255} placeholder="City, Country" className={input} /></Field>
                <Field label="Phone" hint={role === 'MENTOR' ? 'Never shown publicly' : undefined}>
                  <input name="phone" type="tel" value={form.phone} onChange={handleChange} maxLength={20} placeholder="+91 98765 43210" className={input} />
                </Field>
              </div>
              <Field label="Skills"><input name="skills" value={form.skills} onChange={handleChange} maxLength={2000} placeholder="Java, React, DSA" className={input} /></Field>

              {role === 'MENTOR' && (
                <>
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                    <Field label="Designation"><input name="designation" value={form.designation} onChange={handleChange} maxLength={100} placeholder="SDE-2 at Flipkart" className={input} /></Field>
                    <Field label="Experience"><input name="experience" value={form.experience} onChange={handleChange} maxLength={100} placeholder="5 years" className={input} /></Field>
                  </div>
                  <Field label="Price per hour (₹)" hint="Students pay this rate pro-rated to the slot length, plus 18% GST.">
                    <input name="pricePerHour" type="number" min="1" max="100000" value={form.pricePerHour} onChange={handleChange} className={input} />
                  </Field>
                  <label className="flex items-center gap-3 text-slate-300">
                    <input type="checkbox" name="isAvailable" checked={!!form.isAvailable} onChange={handleChange} />
                    Accepting new bookings
                  </label>
                </>
              )}

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <Field label="LinkedIn URL"><input name="linkedinUrl" type="url" value={form.linkedinUrl} onChange={handleChange} maxLength={500} placeholder="https://linkedin.com/in/..." className={input} /></Field>
                <Field label="GitHub URL"><input name="githubUrl" type="url" value={form.githubUrl} onChange={handleChange} maxLength={500} placeholder="https://github.com/..." className={input} /></Field>
              </div>

              <Field label="Resume (PDF, max 5 MB)"
                hint={role === 'MENTOR' ? 'Your resume link is shown on your public profile.' : undefined}>
                <input type="file" accept="application/pdf,.pdf" onChange={e => setResumeFile(e.target.files?.[0] || null)}
                  className="w-full text-slate-400 text-sm file:mr-4 file:py-2 file:px-4 file:rounded-xl file:border-0 file:bg-indigo-600 file:text-white" />
              </Field>
              {fileUrl(form.resumeUrl) && (
                <a href={fileUrl(form.resumeUrl)} target="_blank" rel="noopener noreferrer" className="text-green-400 text-sm hover:underline">
                  View current resume
                </a>
              )}
            </>
          )}

          <button type="submit" disabled={saving}
            className="w-full py-4 bg-indigo-600 rounded-xl font-semibold text-lg hover:bg-indigo-700 transition disabled:opacity-50">
            {saving ? 'Saving...' : 'Save Profile'}
          </button>
        </form>
      </div>
    </div>
  );
}

export default EditProfile;
