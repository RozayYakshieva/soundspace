import { NavLink } from 'react-router-dom'
import { ListIcon, NoteIcon, SearchIcon } from '../icons'

export default function Sidebar() {
    return (
        <aside className="sidebar">
            <div className="sidebar__brand">
                <NoteIcon size={22} />
                <span className="sidebar__name">SoundSpace</span>
            </div>
            <nav className="sidebar__nav">
                <NavLink to="/" className={({ isActive }) => isActive ? 'sidebar__link active' : 'sidebar__link'}>
                    <NoteIcon size={18} />
                    <span>Library</span>
                </NavLink>
                <NavLink to="/playlists" className={({ isActive }) => isActive ? 'sidebar__link active' : 'sidebar__link'}>
                    <ListIcon size={18} />
                    <span>Playlists</span>
                </NavLink>
                <NavLink to="/search" className={({ isActive }) => isActive ? 'sidebar__link active' : 'sidebar__link'}>
                    <SearchIcon size={18} />
                    <span>Search</span>
                </NavLink>
            </nav>
        </aside>
    )
}