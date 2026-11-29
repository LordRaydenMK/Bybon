var project = 'bybon-stg'

function request(method, url, body) {
    var options = {
        method: method,
        headers: {},
    }
    if (body) {
        options.headers['Content-Type'] = 'application/json'
        options.headers.Authorization = 'Bearer owner'
        options.body = JSON.stringify(body)
    }
    var response = http.request(url, options)
    if (!response.ok) {
        throw new Error(method + ' ' + url + ' -> ' + response.status + ' ' + JSON.stringify(response.body))
    }
}

request(
    'DELETE',
    'http://127.0.0.1:8080/emulator/v1/projects/' + project + '/databases/(default)/documents',
)
request(
    'DELETE',
    'http://127.0.0.1:9099/emulator/v1/projects/' + project + '/accounts',
)
request(
    'POST',
    'http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-api-key',
    {
        email: 'maestro@bybon.test',
        password: 'maestro-sync',
        returnSecureToken: true,
    },
)
