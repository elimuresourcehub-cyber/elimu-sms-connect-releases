import { createClient } from "https://esm.sh/@supabase/supabase-js@2.120.1";

const SUPABASE_URL = "https://lrdpkvfkfbggpoivuujz.supabase.co";
const SUPABASE_PUBLISHABLE_KEY = "sb_publishable_FEmnZnORmFdfx4ShHkQQXA_bufs1BDs";
const supabase = createClient(SUPABASE_URL, SUPABASE_PUBLISHABLE_KEY, {
  auth: { flowType: "pkce", autoRefreshToken: true, persistSession: true, detectSessionInUrl: true }
});

const form = document.querySelector("#login-form");
const email = document.querySelector("#email");
const password = document.querySelector("#password");
const submit = document.querySelector("#submit");
const forgot = document.querySelector("#forgot-password");
const resetForm = document.querySelector("#reset-form");
const newPassword = document.querySelector("#new-password");
const confirmPassword = document.querySelector("#confirm-password");
const savePassword = document.querySelector("#save-password");
const backToLogin = document.querySelector("#back-to-login");
const status = document.querySelector("#status");
const panel = document.querySelector("#panel");
const identity = document.querySelector("#identity");
const devices = document.querySelector("#devices");
const logout = document.querySelector("#logout");

function say(message, isError=false) {
  status.textContent = message;
  status.style.color = isError ? "#a32121" : "#53617e";
}
function showSignedOut() {
  panel.style.display = "none";
  resetForm.style.display = "none";
  form.style.display = "block";
  password.value = "";
}
function showRecovery() {
  form.style.display = "none";
  panel.style.display = "none";
  resetForm.style.display = "block";
  say("Choose a new password for your ELIMU administrator account.");
}
async function verifyAdministrator(user) {
  const { data, error } = await supabase.rpc("sms_admin_list_devices");
  if (error) throw new Error("This account is not an approved SMS administrator, or administrator verification is unavailable.");
  form.style.display = "none";
  resetForm.style.display = "none";
  panel.style.display = "block";
  identity.textContent = "Signed in as " + (user.email || "approved administrator");
  devices.replaceChildren();
  const list = Array.isArray(data) ? data : [];
  if (!list.length) {
    const empty = document.createElement("p");
    empty.textContent = "No sender devices are paired yet.";
    devices.append(empty);
  } else {
    for (const item of list) {
      const line = document.createElement("div");
      line.className = "device";
      const name = document.createElement("strong");
      name.textContent = String(item.device_name || "Sender device");
      const detail = document.createElement("div");
      detail.textContent = [item.platform, item.carrier_label, item.status].filter(Boolean).map(String).join(" · ");
      line.append(name, detail);
      devices.append(line);
    }
  }
  say("Administrator identity and role verified by the server.");
}

forgot.addEventListener("click", async () => {
  const address = email.value.trim();
  if (!address) { say("Enter your registered administrator email first.", true); email.focus(); return; }
  forgot.disabled = true;
  say("Requesting a secure password-reset email…");
  try {
    const { error } = await supabase.auth.resetPasswordForEmail(address, {
      redirectTo: window.location.origin + window.location.pathname + "?recovery=1"
    });
    if (error) throw error;
    say("If an account exists for that email, a password-reset link has been sent. Check your inbox and spam folder.");
  } catch (error) {
    say(error instanceof Error ? error.message : "Password reset could not be requested.", true);
  } finally {
    forgot.disabled = false;
  }
});

resetForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  const first = newPassword.value;
  if (first.length < 10) { say("Use at least 10 characters for your new password.", true); return; }
  if (first !== confirmPassword.value) { say("The passwords do not match.", true); return; }
  savePassword.disabled = true;
  say("Updating your password…");
  try {
    const { error } = await supabase.auth.updateUser({ password: first });
    if (error) throw error;
    await supabase.auth.signOut();
    resetForm.reset();
    showSignedOut();
    history.replaceState({}, "", window.location.pathname);
    say("Password changed successfully. You can now sign in with your new password.");
  } catch (error) {
    say(error instanceof Error ? error.message : "Password could not be changed. Request a new reset email.", true);
  } finally {
    savePassword.disabled = false;
  }
});

backToLogin.addEventListener("click", () => {
  showSignedOut();
  say("Enter your administrator email and password to sign in.");
});

form.addEventListener("submit", async (event) => {
  event.preventDefault();
  submit.disabled = true;
  say("Checking your sign-in…");
  try {
    const { data, error } = await supabase.auth.signInWithPassword({
      email: email.value.trim(),
      password: password.value
    });
    if (error || !data.user) throw new Error("Sign in failed. Check your details or use Forgot password.");
    await verifyAdministrator(data.user);
  } catch (error) {
    await supabase.auth.signOut().catch(() => {});
    showSignedOut();
    say(error instanceof Error ? error.message : "Sign in could not be completed.", true);
  } finally {
    submit.disabled = false;
  }
});

logout.addEventListener("click", async () => {
  await supabase.auth.signOut();
  showSignedOut();
  say("You have signed out.");
});

supabase.auth.onAuthStateChange(async (event, session) => {
  if (event === "PASSWORD_RECOVERY" && session) showRecovery();
});

(async () => {
  try {
    const { data: { session } } = await supabase.auth.getSession();
    if (new URLSearchParams(window.location.search).get("recovery") === "1" && session) {
      showRecovery();
      return;
    }
    if (!session) return;
    const { data: { user }, error } = await supabase.auth.getUser();
    if (error || !user) throw new Error("Session expired. Please sign in again.");
    await verifyAdministrator(user);
  } catch (error) {
    await supabase.auth.signOut().catch(() => {});
    showSignedOut();
    say(error instanceof Error ? error.message : "Please sign in again.", true);
  }
})();