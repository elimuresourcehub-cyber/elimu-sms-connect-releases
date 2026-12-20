# ELIMU SMS CONNECT — Admin sign-in portal

Standalone static administrator sign-in page. It is separate from the public ELIMU Resource Hub website.

## Authentication and authorization

- Uses the existing Supabase project `lrdpkvfkfbggpoivuujz` and a public publishable key only.
- Uses Supabase Auth password sign-in and PKCE password recovery. No sign-up or role-management UI exists.
- The **Forgot password?** action emails a one-time recovery link to the entered address. The link returns to this portal, where the user sets and confirms a new password.
- After sign-in, the portal calls `public.sms_admin_list_devices()`; server-side authorization remains mandatory. A password reset does not grant an administrator role.
- Unknown email addresses receive the same generic confirmation message to reduce account enumeration.
- Existing sessions are revalidated on page load; users can sign out.
- No service-role key, SMS provider credential, or password is stored in browser code.

## Required Supabase Auth configuration before use

1. In the existing test project's Authentication URL Configuration, add the exact deployed portal URL (and its recovery query/path) to the Redirect URLs allow-list.
2. Set the Site URL to the dedicated portal URL only if appropriate for this test project; do not change production ELIMU site settings.
3. Ensure Supabase Auth email delivery/SMTP is configured and the Reset Password email template is enabled.
4. Deploy this directory as a separate preview/site over HTTPS. Do not deploy over the production ELIMU Resource Hub website.

The reset flow uses Supabase's PKCE support in supabase-js. The callback origin must match an allowed redirect URL. An email is sent only for a matching account; the browser message intentionally does not reveal whether the email exists.

## Local preview

Serve this directory over HTTPS or localhost. For a real email reset test, the exact callback URL must be allow-listed in Supabase.

## Security

Authorization depends on the server-side RPC and owner/approved-administrator registry, not email-domain checks or editable user metadata. Keep the publishable key public by design; never add a service-role/secret key or Africa's Talking credentials.
