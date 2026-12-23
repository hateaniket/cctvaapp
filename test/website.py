from playwright.sync_api import sync_playwright
import time, base64, httpx as requests,subprocess,sys
url='http://127.0.0.1:8789'
server=subprocess.Popen(['node','test/site.cjs'])
try:
 time.sleep(.4)
 def sync(**data):
    return requests.post(url+'/api/gate',json=dict(op='sync',minutes=60,oldest=t-60000,latest=t+5000,events=[t],detecting=True,line=60,low=5,high=95,dir=0,**data),headers={'Authorization':'Bearer '+'x'*40}).json()
 t=int(time.time()*1000)-6000
 assert requests.post(url+'/api/gate',json={'op':'state'}).status_code==401
 assert requests.post(url+'/api/gate',json={'op':'sync'}).status_code==403
 sync()
 with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
    page=b.new_page(viewport={'width':390,'height':800})
    page.set_default_timeout(6500)
    page.on('pageerror',lambda e:print(e))
    page.goto(url)
    page.fill('form input','87654321')
    page.click('form button')
    page.get_by_text('Incorrect PIN.').wait_for()
    page.fill('form input','12345678')
    page.click('form button')
    page.wait_for_selector('#entries button')
    assert sync()['watch']
    page.click('#entries button')
    time.sleep(.3)
    job=sync()['job']
    assert job['time']==t
    sync(answer={'id':job['id'],'video':base64.b64encode(open(sys.argv[1],'rb').read()).decode()})
    page.wait_for_function("document.querySelector('video').currentTime>0")
    assert page.evaluate("document.body.scrollWidth<=innerWidth")
    page.click('#live')
    page.click('#lock')
    page.wait_for_selector('form')
    print("Browser relay test passed")
    b.close()
finally:
 server.terminate()
