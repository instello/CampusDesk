// Tab-local UI preview only. Replace with the platform session API.
const key = "campusdesk-preview";
export function signIn(email: string) {
  sessionStorage.setItem(key, email);
  window.location.replace("/platform");
}
export function signOut() {
  sessionStorage.removeItem(key);
  window.location.replace("/platform/sign-in");
}
export function currentAdmin() {
  return sessionStorage.getItem(key);
}
