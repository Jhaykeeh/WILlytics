function formatDate(value) {
  return value ? new Date(value).toLocaleDateString() : 'N/A'
}

export default function UserTable({ users, currentUserId, onEdit, onDeactivate, onActivate }) {
  if (!users.length) {
    return <div className="empty-state">No users match the current filters.</div>
  }

  return (
    <div className="table-wrap">
      <table className="data-table">
        <thead>
          <tr>
            <th>Username</th>
            <th>Name</th>
            <th>Email</th>
            <th>Role</th>
            <th>Status</th>
            <th>Password</th>
            <th>Created</th>
            <th>Actions</th>
          </tr>
        </thead>
        <tbody>
          {users.map((user) => (
            <tr key={user.id}>
              <td>{user.username}</td>
              <td>{user.name}</td>
              <td>{user.email}</td>
              <td>{user.role}</td>
              <td>
                <span className={`badge ${user.active ? 'status-active' : 'status-inactive'}`}>
                  {user.active ? 'Active' : 'Inactive'}
                </span>
              </td>
              <td>{user.mustChangePassword ? 'Change required' : 'Set'}</td>
              <td>{formatDate(user.createdAt)}</td>
              <td>
                <div className="row-actions">
                  <button type="button" className="button link" onClick={() => onEdit(user)}>
                    Edit
                  </button>
                  {user.active ? (
                    <button
                      type="button"
                      className="button link danger"
                      onClick={() => onDeactivate(user)}
                      disabled={user.id === currentUserId}
                      title={user.id === currentUserId ? 'You cannot deactivate your own account' : undefined}
                    >
                      Deactivate
                    </button>
                  ) : (
                    <button type="button" className="button link" onClick={() => onActivate(user)}>
                      Activate
                    </button>
                  )}
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
