/**
 * Turns an axios error into text for the user. The backend always answers errors as
 * { timestamp, status, error, message, path }, so "message" is what we show.
 */
export function getErrorMessage(error) {
  const serverMessage = error.response?.data?.message
  if (serverMessage) {
    return serverMessage
  }
  if (error.request) {
    return 'Cannot reach the server. Is the backend running?'
  }
  return 'Something went wrong. Please try again.'
}
