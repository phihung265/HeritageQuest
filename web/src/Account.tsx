import {useEffect,useLayoutEffect,useRef,useState,type FormEvent} from 'react'
import {ArrowRight,Eye,EyeOff,LoaderCircle,LogOut,UserRound,X} from 'lucide-react'
import {auth,errorText,type Account,type Login} from './catalog'
import './account.css'

type Mode='login'|'register'|'profile'|'password'
type Props={account?:Account;disabled:boolean;changed:(login?:Login)=>void}
const roles={TOURIST:'Du khách',ORGANIZER:'Ban tổ chức',ADMIN:'Quản trị viên'}
const titles={login:'Đăng nhập',register:'Tạo tài khoản',profile:'Hồ sơ của bạn',password:'Đổi mật khẩu'}

function Password({name,label,fresh=false}:{name:string;label:string;fresh?:boolean}){
  const [visible,setVisible]=useState(false)
  const explain=fresh&&name==='password'
  return <div className="password-field">
    <label htmlFor={'account-'+name}>{label}</label>
    <div className="password-control">
      <input id={'account-'+name} name={name} type={visible?'text':'password'} required minLength={fresh?10:1}
        aria-describedby={explain?'password-hint':undefined} autoComplete={fresh?'new-password':'current-password'}/>
      <button type="button" className="quiet icon-btn" aria-label={(visible?'Ẩn ':'Hiện ')+label.toLowerCase()}
        aria-pressed={visible} onClick={()=>setVisible(!visible)}>{visible?<EyeOff/>:<Eye/>}</button>
    </div>
    {explain&&<small id="password-hint">Ít nhất 10 ký tự, tối đa 72 byte. Chữ có dấu có thể chiếm nhiều byte.</small>}
  </div>
}

export function AccountMenu({account,disabled,changed}:Props){
  const dialog=useRef<HTMLDialogElement>(null)
  const [mode,setMode]=useState<Mode>()
  const [busy,setBusy]=useState(false)
  const [error,setError]=useState('')
  const [note,setNote]=useState('')
  const guest=account&&!account.email
  const nextMode=mode==='login'?'register':'login'
  function open(next:Mode){
    setMode(next);setNote('');setError('')
  }
  useEffect(()=>{
    if(disabled||account)return
    if(location.hash==='#dang-ky'||location.hash==='#dang-nhap'){
      open(location.hash==='#dang-ky'?'register':'login')
      history.replaceState(history.state,'',location.pathname+location.search)
    }
  },[disabled,account])
  useLayoutEffect(()=>{
    const sheet=dialog.current
    if(!sheet)return
    if(!sheet.open)sheet.showModal()
    sheet.querySelector('input')?.focus()
  },[mode])
  async function logout(){
    if(guest&&!confirm('Bạn chưa tạo tài khoản. Nếu đăng xuất, bạn sẽ không thể quay lại tiến độ khách này. Tiếp tục?'))return
    setBusy(true);setError('')
    try{await auth('logout');dialog.current?.close();changed()}
    catch(e){setError(errorText(e))}
    finally{setBusy(false)}
  }
  async function submit(e:FormEvent<HTMLFormElement>){
    e.preventDefault()
    if(!mode)return
    setError('');setNote('')
    const data:Record<string,string>={}
    new FormData(e.currentTarget).forEach((value,key)=>{data[key]=String(value)})
    if(data.email)data.email=data.email.trim()
    if(data.name)data.name=data.name.trim()
    if('confirmation' in data){
      if(data.password!==data.confirmation){setError('Mật khẩu nhập lại chưa khớp.');return}
      if(new TextEncoder().encode(data.password).length>72){setError('Mật khẩu vượt quá 72 byte. Hãy rút ngắn mật khẩu.');return}
      delete data.confirmation
    }
    setBusy(true)
    try{
      const result=await auth(mode,data)
      if(!result)throw new Error()
      if(mode==='login'||(mode==='register'&&!guest))dialog.current?.close()
      else{
        setMode('profile')
        setNote(mode==='register'?'Đã lưu toàn bộ tiến độ khách vào tài khoản.':mode==='password'?
          'Đã đổi mật khẩu và đăng xuất các phiên khác.':'Đã cập nhật tên hiển thị.')
      }
      changed(result)
    }catch(e){setError(errorText(e))}
    finally{setBusy(false)}
  }
  return <>
    <button className="logout" disabled={disabled||busy} onClick={()=>open(account?'profile':'login')}>
      <UserRound/>{account?(guest?'Khách':'Hồ sơ'):'Đăng nhập'}
    </button>
    {mode&&<dialog ref={dialog} className="preview identity-sheet" aria-labelledby="account-heading"
      onClose={()=>setMode(undefined)}
      onCancel={e=>{if(busy)e.preventDefault()}} onClick={e=>{if(!busy&&e.target===dialog.current)dialog.current.close()}}>
      <div className="sheet">
        <button className="icon-btn close" aria-label="Đóng" disabled={busy} onClick={()=>dialog.current?.close()}><X/></button>
        <div className="identity-mark"><img src="/pavilion.svg" width="36" alt=""/>HeritageQuest</div>
        <h2 id="account-heading">{guest&&mode==='profile'?'Hành trình khách':titles[mode]}</h2>
        {mode==='profile'&&account&&(guest?
          <p>Tạo tài khoản trước khi đăng xuất để giữ các chặng đã đi, bài đọc, điểm thưởng và huy hiệu</p>:
          <p>{account.email}<br/><strong>{roles[account.role]}</strong><br/><small>Mã người dùng · {account.userId}</small></p>)}
        {mode==='login'&&<p>Tiếp tục hành trình đã lưu</p>}
        {mode==='register'&&<p>{guest?'Bạn sẽ giữ được toàn bộ tiến độ khách':'Lưu hành trình để tiếp tục trên thiết bị khác'}</p>}
        {mode==='password'&&<p>Các thiết bị khác sẽ đăng xuất khi bạn đổi mật khẩu</p>}
        {guest&&mode==='profile'?<button className="primary-action" onClick={()=>open('register')}>Đăng ký và giữ tiến độ <ArrowRight/></button>:
        <form key={mode} onSubmit={submit}>
          <fieldset disabled={busy}>
            {(mode==='profile'||mode==='register')&&<label>Tên hiển thị<input name="name" autoComplete="name" required maxLength={80}
              defaultValue={guest?'':account?.name} pattern=".*\S.*"/></label>}
            {(mode==='login'||mode==='register')&&<label>Email<input name="email" type="email" required maxLength={254} autoComplete="username"/></label>}
            {mode==='password'&&<Password name="currentPassword" label="Mật khẩu hiện tại"/>}
            {mode!=='profile'&&<Password name="password" label={mode==='password'?'Mật khẩu mới':'Mật khẩu'} fresh={mode!=='login'}/>}
            {(mode==='password'||mode==='register')&&<>
              <Password name="confirmation" label="Nhập lại mật khẩu" fresh/>
            </>}
            <button className="primary-action" aria-busy={busy}>{busy&&<LoaderCircle className="spinner" aria-hidden/>}{mode==='profile'?'Lưu thay đổi':titles[mode]}</button>
          </fieldset>
        </form>}
        {error&&<p role="alert">{error}</p>}{note&&<p role="status">{note}</p>}
        <div className="identity-actions">
          {mode==='profile'?<>
            {!guest&&<button className="quiet" disabled={busy} onClick={()=>open('password')}>Đổi mật khẩu</button>}
            <button className="quiet" disabled={busy} onClick={logout}><LogOut/>Đăng xuất</button>
          </>:account?<button className="quiet" disabled={busy} onClick={()=>open('profile')}>Quay lại hồ sơ</button>:
          <p className="identity-switch">
            {mode==='login'?'Chưa có tài khoản? ':'Đã có tài khoản? '}
            <a href={busy?undefined:nextMode==='register'?'#dang-ky':'#dang-nhap'} aria-disabled={busy}
              onClick={e=>{
                if(e.ctrlKey||e.metaKey||e.shiftKey||e.altKey)return
                e.preventDefault()
                if(!busy)open(nextMode)
              }}>
              {nextMode==='register'?'Đăng ký':'Đăng nhập'}
            </a>
          </p>}
        </div>
      </div>
    </dialog>}
  </>
}
