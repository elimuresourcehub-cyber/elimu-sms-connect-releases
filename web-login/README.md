# ELIMU SMS CONNECT — Admin sign-in portal

This is a standalone, static administrator sign-in page. It is deliberately separate from the public ELIMU Resource Hub website.

## Authentication and authorization

- Uses the existing Supabase project `lrdpkvfkfbggpoivuujz`.
- Uses the Supabase **publishable** key only. No service-role or provider secret is present in browser code.
- Uses Supabase Auth password sign-in; there is no sign-up or role-management UI.
- After authentication, it calls `public.sms_admin_list_devices()`. That server-side function checks `auth.uid()` against the owner/approved-administrator registry. Client-side metadata is not trusted.
- An unapproved account is signed out and denied access.
- Existing sessions are revalidated on page load. Users can explicitly sign out.
- The page only displays device information returned by the authorized RPC. It does not send SMS or expose provider credentials.

## Local preview

Serve this directory over HTTPS or localhost with any static file server. The Supabase Auth redirect allow-list must include the exact deployed portal URL before password recovery or redirect-based flows are added.

## Isolated Netlify preview deployment

Use this directory as the Netlify **publish directory** with no build command. Deploy only as a separate site or deploy preview. Do not attach it to, replace, or deploy over the production ELIMU Resource Hub site. Configure a dedicated portal hostname before distributing the sign-in link.

## Security notes

- Keep the project publishable key public by design; never add a Supabase secret/service-role key or Africa's Talking credentials here.
- Authorization depends on the server-side `sms_admin_list_devices` RPC, not email-domain checks or editable user metadata.
- The RPC must remain protected by its own `auth.uid()` check and the owner/approved-admin registry.
- HTTPS is mandatory. The accompanying `_headers` file sets a restrictive Content Security Policy and browser security headers.
